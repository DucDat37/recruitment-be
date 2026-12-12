package com.example.recruitment.service;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.NotificationType;
import com.example.recruitment.repository.CompanyFollowerRepository;
import com.example.recruitment.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyFollowerNotificationListenerTest {

	private static final Long COMPANY_ID = 3L;
	private static final Long JOB_ID = 21L;

	@Mock
	private CompanyFollowerRepository followerRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private NotificationService notificationService;

	@Mock
	private NotificationEmailSender emailSender;

	private CompanyFollowerNotificationListener listener;

	@BeforeEach
	void setUp() {
		listener = new CompanyFollowerNotificationListener(followerRepository, companyRepository, notificationService,
				emailSender);
	}

	@Test
	void notifiesEveryFollowerOfTheCompany() {
		Company company = mock(Company.class);
		when(company.getName()).thenReturn("Công ty ABC");
		when(followerRepository.findCandidateIdsByCompanyId(COMPANY_ID)).thenReturn(List.of(7L, 8L));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));

		listener.onJobPublished(new JobPublishedEvent(JOB_ID, COMPANY_ID, "Backend Java"));

		verify(notificationService).record(eq(List.of(7L, 8L)), eq(NotificationType.FOLLOWED_COMPANY_NEW_JOB),
				eq("Công ty ABC vừa đăng tin mới"), anyString(), isNull(), any());
	}

	@Test
	void doesNothingWithoutFollowers() {
		when(followerRepository.findCandidateIdsByCompanyId(COMPANY_ID)).thenReturn(List.of());

		listener.onJobPublished(new JobPublishedEvent(JOB_ID, COMPANY_ID, "Backend Java"));

		verify(notificationService, never()).record(any(), any(), any(), any(), any(), any());
	}
}
