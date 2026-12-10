package com.example.recruitment.service;

import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobAlert;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.entity.enums.UserStatus;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.JobAlertRepository;
import com.example.recruitment.repository.JobSearchFilter;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks one job alert: finds the jobs published since its last check that match it and that the candidate has not
 * applied to, sends one notice for them, and moves {@code last_checked_at} on (decisions P9-12 and P9-13). Each alert
 * runs in its own transaction, so a failure in one alert does not affect the others.
 */
@Component
public class JobAlertChecker {

	static final int BATCH_SIZE = 50;
	static final int MAX_JOB_IDS = 10;

	private final JobAlertRepository alertRepository;
	private final UserRepository userRepository;
	private final PublicJobService publicJobService;
	private final JobSearchRepository jobSearchRepository;
	private final ApplicationRepository applicationRepository;
	private final NotificationService notificationService;
	private final NotificationEmailSender emailSender;

	public JobAlertChecker(JobAlertRepository alertRepository, UserRepository userRepository,
						   PublicJobService publicJobService, JobSearchRepository jobSearchRepository,
						   ApplicationRepository applicationRepository, NotificationService notificationService,
						   NotificationEmailSender emailSender) {
		this.alertRepository = alertRepository;
		this.userRepository = userRepository;
		this.publicJobService = publicJobService;
		this.jobSearchRepository = jobSearchRepository;
		this.applicationRepository = applicationRepository;
		this.notificationService = notificationService;
		this.emailSender = emailSender;
	}

	@Transactional
	public void check(Long alertId, LocalDateTime now) {
		JobAlert alert = alertRepository.findById(alertId).orElse(null);
		if (alert == null || !alert.isEnabled()) {
			return;
		}
		User candidate = userRepository.findById(alert.getCandidateId()).orElse(null);
		if (candidate == null || candidate.getStatus() != UserStatus.ACTIVE) {
			return;
		}
		LocalDateTime since = alert.getLastCheckedAt() != null ? alert.getLastCheckedAt() : alert.getCreatedAt();
		JobSearchFilter filter = publicJobService.toFilter(JobAlertService.searchRequest(alert.getFilters()));
		Scan scan = scanNewJobs(alert.getCandidateId(), filter, since, now);
		if (scan.total() > 0) {
			String body = "Có " + scan.total() + " tin mới khớp với job alert \"" + alert.getName() + "\".";
			notificationService.record(List.of(alert.getCandidateId()), NotificationType.JOB_ALERT,
							"\"" + alert.getName() + "\" có " + scan.total() + " tin mới", body, null,
							Map.of("alertId", alert.getId(), "total", scan.total(), "jobIds", scan.jobIds()))
					.forEach(emailSender::sendAsync);
		}
		alert.setLastCheckedAt(now);
	}

	/** The jobs published after {@code since} that match the filter and that the candidate has not applied to. */
	private Scan scanNewJobs(Long candidateId, JobSearchFilter filter, LocalDateTime since, LocalDateTime now) {
		int total = 0;
		List<Long> jobIds = new ArrayList<>();
		int pageNumber = 0;
		Page<Job> page;
		do {
			page = jobSearchRepository.searchPublic(filter, now, since, PageRequest.of(pageNumber++, BATCH_SIZE));
			List<Long> ids = page.getContent().stream().map(Job::getId).toList();
			if (ids.isEmpty()) {
				break;
			}
			Set<Long> applied = new HashSet<>(applicationRepository.findAppliedJobIds(candidateId, ids));
			for (Long id : ids) {
				if (!applied.contains(id)) {
					total++;
					if (jobIds.size() < MAX_JOB_IDS) {
						jobIds.add(id);
					}
				}
			}
		} while (page.hasNext());
		return new Scan(total, jobIds);
	}

	private record Scan(int total, List<Long> jobIds) {
	}
}
