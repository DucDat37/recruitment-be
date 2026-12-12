package com.example.recruitment.service;

import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.repository.JobAlertRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Checks the job alerts that are due, every 15 minutes (decision P9-12). */
@Slf4j
@Component
public class JobAlertScheduler {

	private final JobAlertRepository alertRepository;
	private final JobAlertChecker checker;
	private final Clock clock;

	@Autowired
	public JobAlertScheduler(JobAlertRepository alertRepository, JobAlertChecker checker) {
		this(alertRepository, checker, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	JobAlertScheduler(JobAlertRepository alertRepository, JobAlertChecker checker, Clock clock) {
		this.alertRepository = alertRepository;
		this.checker = checker;
		this.clock = clock;
	}

	@Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT15M")
	public void checkDueAlerts() {
		LocalDateTime now = LocalDateTime.now(clock);
		List<JobAlert> due = alertRepository.findByEnabledTrue().stream()
				.filter(alert -> isDue(alert, now))
				.toList();
		for (JobAlert alert : due) {
			try {
				checker.check(alert.getId(), now);
			} catch (RuntimeException ex) {
				log.error("Could not check job alert {}: {}", alert.getId(), ex.getMessage());
			}
		}
		if (!due.isEmpty()) {
			log.info("Checked {} due job alert(s)", due.size());
		}
	}

	/** Due once its frequency has passed since the last check, or since creation if it was never checked. */
	static boolean isDue(JobAlert alert, LocalDateTime now) {
		LocalDateTime base = alert.getLastCheckedAt() != null ? alert.getLastCheckedAt() : alert.getCreatedAt();
		return !base.plus(alert.getFrequency().period()).isAfter(now);
	}
}
