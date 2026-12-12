package com.example.recruitment.service;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.repository.CompanyFollowerRepository;
import com.example.recruitment.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Map;

/**
 * Tells the followers of a company when it publishes a job for the first time (UC-42, decision P9-5). The notice is
 * in-app only (P9-7). Failures are logged: the job is already published.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyFollowerNotificationListener {

	private final CompanyFollowerRepository followerRepository;
	private final CompanyRepository companyRepository;
	private final NotificationService notificationService;
	private final NotificationEmailSender emailSender;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onJobPublished(JobPublishedEvent event) {
		try {
			List<Long> followerIds = followerRepository.findCandidateIdsByCompanyId(event.companyId());
			if (followerIds.isEmpty()) {
				return;
			}
			String companyName = companyRepository.findById(event.companyId()).map(Company::getName)
					.orElse("Công ty bạn theo dõi");
			notificationService.record(followerIds, NotificationType.FOLLOWED_COMPANY_NEW_JOB,
							companyName + " vừa đăng tin mới",
							"Tin \"" + event.title() + "\" vừa được đăng.", null,
							Map.of("companyId", event.companyId(), "jobId", event.jobId()))
					.forEach(emailSender::sendAsync);
		} catch (RuntimeException ex) {
			log.error("Could not notify followers of company {} about job {}: {}", event.companyId(), event.jobId(),
					ex.getMessage());
		}
	}
}
