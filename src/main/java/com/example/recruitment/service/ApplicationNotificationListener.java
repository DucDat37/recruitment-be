package com.example.recruitment.service;

import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.NotificationRecipientRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

/**
 * Turns application changes into notifications (UC-34, UC-35, UC-37). Runs after the commit, so nothing is sent for a
 * change that rolled back (decision P8-3). Failures are logged here: the change is already saved.
 */
@Slf4j
@Component
public class ApplicationNotificationListener {

	private static final List<MembershipRole> MANAGER_ROLES = List.of(MembershipRole.OWNER, MembershipRole.ADMIN);
	private static final Map<ApplicationStatus, String> STATUS_LABELS = Map.of(
			ApplicationStatus.APPLIED, "Đã nộp",
			ApplicationStatus.REVIEWING, "Đang xem xét",
			ApplicationStatus.INTERVIEWING, "Phỏng vấn",
			ApplicationStatus.OFFERED, "Được đề nghị",
			ApplicationStatus.HIRED, "Đã tuyển",
			ApplicationStatus.REJECTED, "Không được chọn",
			ApplicationStatus.WITHDRAWN, "Đã rút");

	private final NotificationService notificationService;
	private final NotificationEmailSender emailSender;
	private final NotificationRecipientRepository recipientRepository;
	private final JobRepository jobRepository;
	private final String frontendUrl;

	public ApplicationNotificationListener(NotificationService notificationService,
										   NotificationEmailSender emailSender,
										   NotificationRecipientRepository recipientRepository,
										   JobRepository jobRepository,
										   @Value("${app.frontend-url}") String frontendUrl) {
		this.notificationService = notificationService;
		this.emailSender = emailSender;
		this.recipientRepository = recipientRepository;
		this.jobRepository = jobRepository;
		this.frontendUrl = frontendUrl;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onApplicationStatusChanged(ApplicationStatusChangedEvent event) {
		try {
			Job job = jobRepository.findById(event.jobId()).orElse(null);
			if (job == null) {
				return;
			}
			if (event.newStatus() == ApplicationStatus.WITHDRAWN) {
				notifyManagers(event, job, NotificationType.APPLICATION_WITHDRAWN,
						"Ứng viên đã rút đơn",
						"Ứng viên đã rút đơn ứng tuyển cho tin \"" + job.getTitle() + "\".");
			} else if (event.oldStatus() == null) {
				notifyManagers(event, job, NotificationType.APPLICATION_SUBMITTED,
						"Có đơn ứng tuyển mới",
						"Có ứng viên vừa nộp đơn cho tin \"" + job.getTitle() + "\".");
			} else {
				notifyCandidate(event, job);
			}
		} catch (RuntimeException ex) {
			log.error("Could not send notifications for application {}: {}", event.applicationId(), ex.getMessage());
		}
	}

	/** Tells the company's managers and the job's creator, except the person who made the change. */
	private void notifyManagers(ApplicationStatusChangedEvent event, Job job, NotificationType type, String title,
								String body) {
		List<Long> recipients = recipientRepository.findCompanyRecipientIds(job.getCompanyId(), MANAGER_ROLES,
						job.getCreatedBy()).stream()
				.filter(id -> !id.equals(event.changedBy()))
				.toList();
		dispatch(recipients, type, title, body, null,
				Map.of("applicationId", event.applicationId(), "jobId", event.jobId()));
	}

	/** Tells the candidate that a recruiter moved the application to a new status. */
	private void notifyCandidate(ApplicationStatusChangedEvent event, Job job) {
		String label = STATUS_LABELS.getOrDefault(event.newStatus(), event.newStatus().name());
		dispatch(List.of(event.candidateId()), NotificationType.APPLICATION_STATUS_CHANGED,
				"Trạng thái đơn ứng tuyển đã thay đổi",
				"Đơn của bạn cho tin \"" + job.getTitle() + "\" đã chuyển sang trạng thái: " + label + ".",
				frontendUrl + "/candidate/applications",
				Map.of("applicationId", event.applicationId(), "jobId", event.jobId(),
						"newStatus", event.newStatus().name()));
	}

	private void dispatch(List<Long> recipients, NotificationType type, String title, String body, String link,
						  Map<String, Object> payload) {
		if (recipients.isEmpty()) {
			return;
		}
		notificationService.record(recipients, type, title, body, link, payload).forEach(emailSender::sendAsync);
	}
}
