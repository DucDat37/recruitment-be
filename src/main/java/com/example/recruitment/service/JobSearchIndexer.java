package com.example.recruitment.service;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Keeps {@code jobs.search_text} and {@code jobs.location_search} in step with their sources. Saving a job writes
 * them itself; this covers rows written outside the application (seed or mock SQL), rows older than the current
 * format, and a renamed company. Only rows that differ are written.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JobSearchIndexer {

	private final JobRepository jobRepository;
	private final CompanyRepository companyRepository;

	@EventListener(ApplicationReadyEvent.class)
	@Transactional
	public void reindexAll() {
		int changed = reindex(jobRepository.findAll());
		if (changed > 0) {
			log.info("Rebuilt the search columns of {} job posting(s)", changed);
		}
	}

	@Transactional
	public void reindexCompany(Long companyId) {
		reindex(jobRepository.findByCompanyId(companyId));
	}

	private int reindex(List<Job> jobs) {
		Map<Long, String> companyNames = companyRepository
				.findAllById(jobs.stream().map(Job::getCompanyId).distinct().toList()).stream()
				.collect(Collectors.toMap(Company::getId, Company::getName, (first, second) -> first));
		int changed = 0;
		for (Job job : jobs) {
			String searchText = JobText.searchText(job.getTitle(), job.getRequirements(), job.getDescription(),
					companyNames.get(job.getCompanyId()));
			String locationSearch = JobText.normalizeOrNull(job.getLocation());
			if (!Objects.equals(searchText, job.getSearchText())
					|| !Objects.equals(locationSearch, job.getLocationSearch())) {
				jobRepository.updateSearchColumns(job.getId(), searchText, locationSearch);
				changed++;
			}
		}
		return changed;
	}
}
