package com.example.recruitment.service;

import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.repository.JobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobExpirySchedulerTest {

	@Mock
	private JobRepository jobRepository;

	@Test
	void marksPublishedJobsPastTheirExpiry() {
		LocalDateTime now = LocalDateTime.of(2026, 12, 8, 10, 0);
		Clock clock = Clock.fixed(now.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		when(jobRepository.expire(JobStatus.PUBLISHED, JobStatus.EXPIRED, now)).thenReturn(3);

		new JobExpiryScheduler(jobRepository, clock).expirePublishedJobs();

		verify(jobRepository).expire(JobStatus.PUBLISHED, JobStatus.EXPIRED, now);
	}
}
