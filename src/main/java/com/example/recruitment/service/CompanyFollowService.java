package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.interaction.CompanyFollowResponse;
import com.example.recruitment.dto.job.PublicCompanyResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyFollower;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyFollowerRepository;
import com.example.recruitment.repository.CompanyRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Companies a candidate follows (UC-39). Only a verified company can be followed (decision P9-4). A followed company
 * that is no longer verified stays in the list, marked unavailable, and can still be unfollowed.
 */
@Service
public class CompanyFollowService {

	static final int DEFAULT_PAGE_SIZE = 20;
	static final int MAX_PAGE_SIZE = 50;

	private final CompanyFollowerRepository followerRepository;
	private final CompanyRepository companyRepository;
	private final Clock clock;

	@Autowired
	public CompanyFollowService(CompanyFollowerRepository followerRepository, CompanyRepository companyRepository) {
		this(followerRepository, companyRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	CompanyFollowService(CompanyFollowerRepository followerRepository, CompanyRepository companyRepository,
						 Clock clock) {
		this.followerRepository = followerRepository;
		this.companyRepository = companyRepository;
		this.clock = clock;
	}

	/** Follows a verified company (UC-39). */
	@Transactional
	public CompanyFollowResponse follow(Long candidateId, Long companyId) {
		LocalDateTime now = now();
		Company company = companyRepository.findById(companyId)
				.filter(found -> found.getStatus() == CompanyStatus.VERIFIED)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty hoặc công ty chưa được duyệt."));
		if (followerRepository.existsByCandidateIdAndCompanyId(candidateId, companyId)) {
			throw alreadyFollowed();
		}
		try {
			followerRepository.saveAndFlush(new CompanyFollower(candidateId, companyId, now));
		} catch (DataIntegrityViolationException ex) {
			// Two follows at once: the primary key refuses the second.
			throw alreadyFollowed();
		}
		long openJobs = countOpenJobs(List.of(companyId), now).getOrDefault(companyId, 0L);
		return new CompanyFollowResponse(now, true, openJobs, listCompany(company));
	}

	/** Stops following a company, whatever its status now (UC-39). */
	@Transactional
	public void unfollow(Long candidateId, Long companyId) {
		if (followerRepository.deleteByCandidateIdAndCompanyId(candidateId, companyId) == 0) {
			throw new ApiException(HttpStatus.NOT_FOUND, "COMPANY_FOLLOW_NOT_FOUND", "Bạn chưa theo dõi công ty này.");
		}
	}

	/** The companies the caller follows, most recently followed first (UC-39). */
	@Transactional(readOnly = true)
	public PageResponse<CompanyFollowResponse> list(Long candidateId, int page, int size) {
		Page<CompanyFollower> result = followerRepository.findByCandidateId(candidateId,
				PageRequest.of(Math.max(page, 0), size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE),
						Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("companyId"))));
		List<CompanyFollower> entries = result.getContent();
		if (entries.isEmpty()) {
			return PageResponse.of(List.of(), result);
		}
		Set<Long> companyIds = entries.stream().map(CompanyFollower::getCompanyId).collect(Collectors.toSet());
		Map<Long, Company> companies = companyRepository.findAllById(companyIds).stream()
				.collect(Collectors.toMap(Company::getId, Function.identity()));
		Map<Long, Long> openJobs = countOpenJobs(companyIds, now());
		List<CompanyFollowResponse> items = entries.stream()
				.filter(entry -> companies.containsKey(entry.getCompanyId()))
				.map(entry -> {
					Company company = companies.get(entry.getCompanyId());
					boolean available = company.getStatus() == CompanyStatus.VERIFIED;
					long open = available ? openJobs.getOrDefault(company.getId(), 0L) : 0L;
					return new CompanyFollowResponse(entry.getCreatedAt(), available, open, listCompany(company));
				})
				.toList();
		return PageResponse.of(items, result);
	}

	/** Open job counts of the given companies, keyed by company id. */
	private Map<Long, Long> countOpenJobs(Collection<Long> companyIds, LocalDateTime now) {
		return followerRepository.countOpenJobs(companyIds, JobStatus.PUBLISHED, now).stream()
				.collect(Collectors.toMap(CompanyFollowerRepository.OpenJobCount::getCompanyId,
						CompanyFollowerRepository.OpenJobCount::getOpenCount));
	}

	/** The company as the list shows it: the same fields as a job card, without the details of the company page. */
	private static PublicCompanyResponse listCompany(Company company) {
		return new PublicCompanyResponse(company.getId(), company.getName(), company.getSlug(), company.getLogoUrl(), null, null,
				null, null, null);
	}

	private static ApiException alreadyFollowed() {
		return new ApiException(HttpStatus.CONFLICT, "COMPANY_ALREADY_FOLLOWED", "Bạn đã theo dõi công ty này.");
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
