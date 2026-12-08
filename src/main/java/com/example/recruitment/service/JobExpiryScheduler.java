package com.example.recruitment.service;

import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.repository.JobRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Writes EXPIRED on PUBLISHED jobs whose {@code expires_at} has passed (UC-25). Every query already treats such a
 * job as expired, so this only keeps the stored status in step; a late or skipped run (for example while the server
 * sleeps) shows nothing wrong to users.
 */
@Slf4j
@Component
public class JobExpiryScheduler {

	private final JobRepository jobRepository;
	private final Clock clock;

	@Autowired
	public JobExpiryScheduler(JobRepository jobRepository) {
		this(jobRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	JobExpiryScheduler(JobRepository jobRepository, Clock clock) {
		this.jobRepository = jobRepository;
		this.clock = clock;
	}

	@Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15M")
	@Transactional
	public void expirePublishedJobs() {
		int expired = jobRepository.expire(JobStatus.PUBLISHED, JobStatus.EXPIRED, LocalDateTime.now(clock));
		if (expired > 0) {
			log.info("Marked {} job posting(s) EXPIRED", expired);
		}
	}
}
