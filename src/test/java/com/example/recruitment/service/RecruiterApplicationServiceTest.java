package com.example.recruitment.service;

import com.example.recruitment.dto.application.ApplicationMatchResponse;
import com.example.recruitment.dto.application.ChangeApplicationStatusRequest;
import com.example.recruitment.dto.application.RecruiterApplicationResponse;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.entity.Application;
import com.example.recruitment.entity.ApplicationStatusHistory;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.MatchResult;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.MatchStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.ApplicationStatusHistoryRepository;
import com.example.recruitment.repository.CandidateProfileRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.MatchResultRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.ResumeRepository;
import com.example.recruitment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecruiterApplicationServiceTest {

	private static final Long RECRUITER_ID = 4L;
	private static final Long OTHER_RECRUITER_ID = 5L;
	private static final Long COMPANY_ID = 3L;
	private static final Long OTHER_COMPANY_ID = 7L;
	private static final Long JOB_ID = 1L;
	private static final Long CANDIDATE_ID = 8L;
	private static final Long RESUME_ID = 13L;
	private static final Long APPLICATION_ID = 51L;
	private static final Long MODEL_VERSION_ID = 11L;
	private static final String STORAGE_KEY = "resumes/8/cv-13.pdf";
	private static final Duration LINK_TTL = Duration.ofMinutes(5);
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 10, 0);

	@Mock
	private ApplicationRepository applicationRepository;

	@Mock
	private ApplicationStatusHistoryRepository historyRepository;

	@Mock
	private JobRepository jobRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CandidateProfileRepository candidateProfileRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private MatchResultRepository matchResultRepository;

	@Mock
	private ModelVersionRepository modelVersionRepository;

	@Mock
	private CloudinaryStorageService storageService;

	@Mock
	private ApplicationEventPublisher eventPublisher;

	private Clock clock;
	private RecruiterApplicationService service;

	@BeforeEach
	void setUp() {
		clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new RecruiterApplicationService(applicationRepository, historyRepository, jobRepository,
				recruiterProfileRepository, candidateProfileRepository, userRepository, resumeRepository,
				matchResultRepository, modelVersionRepository, storageService, eventPublisher, LINK_TTL, clock);
	}

	@Test
	void changeStatusMovesOneStepForwardAndRecordsTheNote() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		Application application = application(ApplicationStatus.APPLIED);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID)).thenReturn(Optional.of(application));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));

		RecruiterApplicationResponse response = service.changeStatus(RECRUITER_ID, APPLICATION_ID,
				new ChangeApplicationStatusRequest(ApplicationStatus.REVIEWING, "  Hồ sơ tốt  "));

		assertThat(response.status()).isEqualTo(ApplicationStatus.REVIEWING);
		assertThat(application.getUpdatedAt()).isEqualTo(NOW);
		ArgumentCaptor<ApplicationStatusHistory> history = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
		verify(historyRepository).save(history.capture());
		assertThat(history.getValue().getOldStatus()).isEqualTo(ApplicationStatus.APPLIED);
		assertThat(history.getValue().getNewStatus()).isEqualTo(ApplicationStatus.REVIEWING);
		assertThat(history.getValue().getNote()).isEqualTo("Hồ sơ tốt");
		assertThat(history.getValue().getChangedBy()).isEqualTo(RECRUITER_ID);
		verify(eventPublisher).publishEvent(any(ApplicationStatusChangedEvent.class));
	}

	@Test
	void changeStatusSkippingAStepIsRejected() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));

		assertError(() -> service.changeStatus(RECRUITER_ID, APPLICATION_ID,
						new ChangeApplicationStatusRequest(ApplicationStatus.OFFERED, null)),
				HttpStatus.BAD_REQUEST, "INVALID_APPLICATION_STATUS_TRANSITION");
		verify(historyRepository, never()).save(any());
	}

	@Test
	void changeStatusOfAWithdrawnApplicationIsRejected() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.WITHDRAWN)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));

		assertError(() -> service.changeStatus(RECRUITER_ID, APPLICATION_ID,
						new ChangeApplicationStatusRequest(ApplicationStatus.REJECTED, null)),
				HttpStatus.BAD_REQUEST, "INVALID_APPLICATION_STATUS_TRANSITION");
	}

	@Test
	void applicationOfAnotherCompanyIsNotFound() {
		givenProfile(MembershipRole.OWNER, OTHER_COMPANY_ID);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));

		assertError(() -> service.changeStatus(RECRUITER_ID, APPLICATION_ID,
						new ChangeApplicationStatusRequest(ApplicationStatus.REVIEWING, null)),
				HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND");
	}

	@Test
	void memberCannotHandleApplicationsOfAnotherRecruitersJob() {
		givenProfile(MembershipRole.MEMBER, COMPANY_ID);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(OTHER_RECRUITER_ID)));

		assertError(() -> service.changeStatus(RECRUITER_ID, APPLICATION_ID,
						new ChangeApplicationStatusRequest(ApplicationStatus.REVIEWING, null)),
				HttpStatus.FORBIDDEN, "JOB_PERMISSION_DENIED");
	}

	@Test
	void matchIsUnavailableWhileTheJobIsNotVisible() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(applicationRepository.findById(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));
		when(jobRepository.findVisibleIds(List.of(JOB_ID), JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(List.of());

		ApplicationMatchResponse response = service.getMatch(RECRUITER_ID, APPLICATION_ID);

		assertThat(response.status()).isEqualTo(MatchStatus.UNAVAILABLE);
		assertThat(response.score()).isNull();
		verify(matchResultRepository, never()).findByResumeIdAndJobIdAndModelVersionId(any(), any(), any());
	}

	@Test
	void matchIsPendingWithoutAScore() {
		givenScorableApplication();
		when(matchResultRepository.findByResumeIdAndJobIdAndModelVersionId(RESUME_ID, JOB_ID, MODEL_VERSION_ID))
				.thenReturn(Optional.empty());

		ApplicationMatchResponse response = service.getMatch(RECRUITER_ID, APPLICATION_ID);

		assertThat(response.status()).isEqualTo(MatchStatus.PENDING);
		assertThat(response.reason()).isNull();
	}

	@Test
	void matchIsReadyWithTheReasonOfTheSubmittedResume() {
		givenScorableApplication();
		MatchResult match = new MatchResult(RESUME_ID, JOB_ID, MODEL_VERSION_ID, new BigDecimal("0.71000"),
				new BigDecimal("0.55000"), new BigDecimal("0.75000"),
				Map.of("matchedSkills", List.of(Map.of("skillId", 1, "name", "Java", "isRequired", true)),
						"missingSkills", List.of(Map.of("skillId", 2, "name", "Docker", "isRequired", true))),
				NOW.minusHours(1));
		when(matchResultRepository.findByResumeIdAndJobIdAndModelVersionId(RESUME_ID, JOB_ID, MODEL_VERSION_ID))
				.thenReturn(Optional.of(match));

		ApplicationMatchResponse response = service.getMatch(RECRUITER_ID, APPLICATION_ID);

		assertThat(response.status()).isEqualTo(MatchStatus.READY);
		assertThat(response.score()).isEqualByComparingTo("0.71");
		assertThat(response.reason().matchedSkills()).containsExactly("Java");
		assertThat(response.reason().missingRequiredSkills()).containsExactly("Docker");
		assertThat(response.summary()).startsWith("Khớp 1/2 kỹ năng: Java.");
	}

	@Test
	void resumeLinkUsesTheSubmittedFile() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(applicationRepository.findById(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));
		when(storageService.createDownloadUrl(STORAGE_KEY, clock.instant().plus(LINK_TTL)))
				.thenReturn("https://files.example/cv-13");

		ResumeFileResponse response = service.getResumeLink(RECRUITER_ID, APPLICATION_ID);

		assertThat(response.url()).isEqualTo("https://files.example/cv-13");
		assertThat(response.expiresAt()).isEqualTo(clock.instant().plus(LINK_TTL));
	}

	@Test
	void matchesRejectAThresholdAboveOne() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));

		assertError(() -> service.listMatches(RECRUITER_ID, JOB_ID, new BigDecimal("1.5"), 0, 20),
				HttpStatus.BAD_REQUEST, "INVALID_MIN_SCORE");
	}

	private void givenScorableApplication() {
		givenProfile(MembershipRole.OWNER, COMPANY_ID);
		when(applicationRepository.findById(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job(RECRUITER_ID)));
		when(jobRepository.findVisibleIds(List.of(JOB_ID), JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(List.of(JOB_ID));
		when(modelVersionRepository.findActiveMatching())
				.thenReturn(Optional.of(new ModelVersion(MODEL_VERSION_ID, "skill-semantic", "1")));
	}

	private void givenProfile(MembershipRole role, Long companyId) {
		when(recruiterProfileRepository.findById(RECRUITER_ID))
				.thenReturn(Optional.of(new RecruiterProfile(RECRUITER_ID, companyId, "Nhà tuyển dụng", role)));
	}

	private static void assertError(Runnable call, HttpStatus status, String code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, error -> {
			assertThat(error.getStatus()).isEqualTo(status);
			assertThat(error.getCode()).isEqualTo(code);
		});
	}

	private static Job job(Long createdBy) {
		Job job = new Job(COMPANY_ID, createdBy);
		job.setId(JOB_ID);
		job.setStatus(JobStatus.PUBLISHED);
		job.setExpiresAt(NOW.plusDays(10));
		return job;
	}

	private static Application application(ApplicationStatus status) {
		Application application = new Application(JOB_ID, CANDIDATE_ID, RESUME_ID, STORAGE_KEY, null,
				NOW.minusDays(1));
		application.setId(APPLICATION_ID);
		application.setStatus(status);
		return application;
	}
}
