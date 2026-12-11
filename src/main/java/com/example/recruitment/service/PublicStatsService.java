package com.example.recruitment.service;

import com.example.recruitment.common.TtlCache;
import com.example.recruitment.dto.dashboard.PublicStatsResponse;
import com.example.recruitment.dto.dashboard.PublicStatsResponse.DailyJobCount;
import com.example.recruitment.dto.dashboard.PublicStatsResponse.IndustryJobCount;
import com.example.recruitment.dto.dashboard.PublicStatsResponse.LatestJob;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Market statistics shown without login (UC-52, plan P11-9). Cached for five minutes (plan P11-10). */
@Service
public class PublicStatsService {

	static final int TREND_DAYS = 30;
	static final int LATEST_COUNT = 10;
	static final Duration CACHE_TTL = Duration.ofMinutes(5);
	private static final String KEY = "public";

	private final JobRepository jobRepository;
	private final CompanyRepository companyRepository;
	private final Clock clock;
	private final TtlCache<String, PublicStatsResponse> cache;

	@Autowired
	public PublicStatsService(JobRepository jobRepository, CompanyRepository companyRepository) {
		this(jobRepository, companyRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	PublicStatsService(JobRepository jobRepository, CompanyRepository companyRepository, Clock clock) {
		this.jobRepository = jobRepository;
		this.companyRepository = companyRepository;
		this.clock = clock;
		this.cache = new TtlCache<>(CACHE_TTL, clock);
	}

	@Transactional(readOnly = true)
	public PublicStatsResponse stats() {
		return cache.get(KEY, this::load);
	}

	private PublicStatsResponse load() {
		LocalDateTime now = LocalDateTime.now(clock);
		LocalDate today = now.toLocalDate();
		LocalDate firstDay = today.minusDays(TREND_DAYS - 1L);

		Map<LocalDate, Long> perDay = new HashMap<>();
		for (Object[] row : jobRepository.countPublishedPerDaySince(firstDay.atStartOfDay())) {
			perDay.put(toLocalDate(row[0]), ((Number) row[1]).longValue());
		}
		List<DailyJobCount> trend = new ArrayList<>();
		for (LocalDate day = firstDay; !day.isAfter(today); day = day.plusDays(1)) {
			trend.add(new DailyJobCount(day, perDay.getOrDefault(day, 0L)));
		}

		List<IndustryJobCount> industries = new ArrayList<>();
		for (Object[] row : jobRepository.countOpenByRootCategory(now)) {
			industries.add(new IndustryJobCount(((Number) row[0]).longValue(), (String) row[1],
					((Number) row[2]).longValue()));
		}

		List<Job> latest = jobRepository.findLatestOpen(now, PageRequest.of(0, LATEST_COUNT));
		Map<Long, String> companyNames = new HashMap<>();
		if (!latest.isEmpty()) {
			List<Long> companyIds = latest.stream().map(Job::getCompanyId).distinct().toList();
			for (Company company : companyRepository.findAllById(companyIds)) {
				companyNames.put(company.getId(), company.getName());
			}
		}
		List<LatestJob> latestJobs = latest.stream()
				.map(job -> new LatestJob(job.getId(), job.getTitle(),
						companyNames.getOrDefault(job.getCompanyId(), ""), job.getLocation(), job.getPublishedAt()))
				.toList();

		return new PublicStatsResponse(
				jobRepository.countOpenPublishedSince(now, now.minusHours(24)),
				jobRepository.countOpen(now),
				jobRepository.countHiringCompanies(now),
				trend,
				industries,
				latestJobs);
	}

	/** The database may return a {@code java.sql.Date} or a {@code LocalDate} for a DATE expression. */
	static LocalDate toLocalDate(Object value) {
		if (value instanceof java.sql.Date date) {
			return date.toLocalDate();
		}
		if (value instanceof LocalDate day) {
			return day;
		}
		return LocalDate.parse(value.toString().substring(0, 10));
	}
}
