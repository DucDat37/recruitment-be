package com.example.recruitment.service;

import com.example.recruitment.dto.application.CandidateApplicationResponse;
import com.example.recruitment.dto.application.SubmitApplicationRequest;
import com.example.recruitment.entity.Application;
import com.example.recruitment.entity.ApplicationStatusHistory;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.enums.ApplicationStatus;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.ApplicationStatusHistoryRepository;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.ResumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.time.Clock;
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
class CandidateApplicationServiceTest {

	private static final Long CANDIDATE_ID = 8L;
	private static final Long OTHER_CANDIDATE_ID = 9L;
	private static final Long JOB_ID = 1L;
	private static final Long COMPANY_ID = 3L;
	private static final Long RESUME_ID = 13L;
	private static final Long APPLICATION_ID = 51L;
	private static final String STORAGE_KEY = "resumes/8/cv-13.pdf";
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 10, 0);

	@Mock
	private ApplicationRepository applicationRepository;

	@Mock
	private ApplicationStatusHistoryRepository historyRepository;

	@Mock
	private JobRepository jobRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private CandidateJobEventRepository eventRepository;

	@Mock
	private ApplicationEventPublisher eventPublisher;

	private CandidateApplicationService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new CandidateApplicationService(applicationRepository, historyRepository, jobRepository,
				companyRepository, resumeRepository, eventRepository, eventPublisher, clock);
	}

	@Test
	void submitKeepsTheResumeFileAndRecordsHistoryAndApplyEvent() {
		givenVisibleJob();
		when(applicationRepository.findByJobIdAndCandidateId(JOB_ID, CANDIDATE_ID)).thenReturn(Optional.empty());
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(RESUME_ID, CANDIDATE_ID))
				.thenReturn(Optional.of(resume()));
		when(applicationRepository.saveAndFlush(any(Application.class))).thenAnswer(invocation -> {
			Application saved = invocation.getArgument(0);
			saved.setId(APPLICATION_ID);
			return saved;
		});
		when(companyRepository.findAllById(any())).thenReturn(List.of(company()));

		CandidateApplicationResponse response = service.submit(CANDIDATE_ID,
				new SubmitApplicationRequest(JOB_ID, RESUME_ID, "  Xin chào  "));

		ArgumentCaptor<Application> application = ArgumentCaptor.forClass(Application.class);
		verify(applicationRepository).saveAndFlush(application.capture());
		assertThat(application.getValue().getResumeSnapshotKey()).isEqualTo(STORAGE_KEY);
		assertThat(application.getValue().getCoverLetter()).isEqualTo("Xin chào");
		assertThat(application.getValue().getStatus()).isEqualTo(ApplicationStatus.APPLIED);

		ArgumentCaptor<ApplicationStatusHistory> history = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
		verify(historyRepository).save(history.capture());
		assertThat(history.getValue().getOldStatus()).isNull();
		assertThat(history.getValue().getNewStatus()).isEqualTo(ApplicationStatus.APPLIED);

		ArgumentCaptor<CandidateJobEvent> event = ArgumentCaptor.forClass(CandidateJobEvent.class);
		verify(eventRepository).save(event.capture());
		assertThat(event.getValue().getEventType()).isEqualTo(JobEventType.APPLY);
		assertThat(event.getValue().getMetadata()).isEqualTo(Map.of("applicationId", APPLICATION_ID));

		ArgumentCaptor<ApplicationStatusChangedEvent> published =
				ArgumentCaptor.forClass(ApplicationStatusChangedEvent.class);
		verify(eventPublisher).publishEvent(published.capture());
		assertThat(published.getValue().newStatus()).isEqualTo(ApplicationStatus.APPLIED);
		assertThat(published.getValue().oldStatus()).isNull();

		assertThat(response.id()).isEqualTo(APPLICATION_ID);
		assertThat(response.job().companyName()).isEqualTo("Công ty A");
		assertThat(response.resume().id()).isEqualTo(RESUME_ID);
	}

	@Test
	void submitToAJobNotOpenIsRejected() {
		when(jobRepository.findVisible(JOB_ID, JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(Optional.empty());

		assertError(() -> service.submit(CANDIDATE_ID, new SubmitApplicationRequest(JOB_ID, RESUME_ID, null)),
				HttpStatus.BAD_REQUEST, "JOB_NOT_OPEN");
		verify(applicationRepository, never()).saveAndFlush(any());
	}

	@Test
	void submitTwiceIsRejected() {
		givenVisibleJob();
		when(applicationRepository.findByJobIdAndCandidateId(JOB_ID, CANDIDATE_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.REVIEWING)));

		assertError(() -> service.submit(CANDIDATE_ID, new SubmitApplicationRequest(JOB_ID, RESUME_ID, null)),
				HttpStatus.CONFLICT, "APPLICATION_ALREADY_EXISTS");
	}

	@Test
	void submitAgainAfterWithdrawingIsRejected() {
		givenVisibleJob();
		when(applicationRepository.findByJobIdAndCandidateId(JOB_ID, CANDIDATE_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.WITHDRAWN)));

		assertError(() -> service.submit(CANDIDATE_ID, new SubmitApplicationRequest(JOB_ID, RESUME_ID, null)),
				HttpStatus.CONFLICT, "APPLICATION_WITHDRAWN");
	}

	@Test
	void submitWithAResumeThatIsNotTheCandidatesIsRejected() {
		givenVisibleJob();
		when(applicationRepository.findByJobIdAndCandidateId(JOB_ID, CANDIDATE_ID)).thenReturn(Optional.empty());
		when(resumeRepository.findByIdAndCandidateIdAndDeletedAtIsNull(RESUME_ID, CANDIDATE_ID))
				.thenReturn(Optional.empty());

		assertError(() -> service.submit(CANDIDATE_ID, new SubmitApplicationRequest(JOB_ID, RESUME_ID, null)),
				HttpStatus.BAD_REQUEST, "INVALID_RESUME");
	}

	@Test
	void withdrawAnOpenApplicationRecordsTheChange() {
		Application application = application(ApplicationStatus.REVIEWING);
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID)).thenReturn(Optional.of(application));
		when(jobRepository.findById(JOB_ID)).thenReturn(Optional.of(job()));
		when(companyRepository.findAllById(any())).thenReturn(List.of(company()));
		when(resumeRepository.findAllById(any())).thenReturn(List.of(resume()));

		CandidateApplicationResponse response = service.withdraw(CANDIDATE_ID, APPLICATION_ID);

		assertThat(response.status()).isEqualTo(ApplicationStatus.WITHDRAWN);
		assertThat(application.getUpdatedAt()).isEqualTo(NOW);
		ArgumentCaptor<ApplicationStatusHistory> history = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
		verify(historyRepository).save(history.capture());
		assertThat(history.getValue().getOldStatus()).isEqualTo(ApplicationStatus.REVIEWING);
		assertThat(history.getValue().getNewStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
		verify(eventPublisher).publishEvent(any(ApplicationStatusChangedEvent.class));
	}

	@Test
	void withdrawAHiredApplicationIsRejected() {
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.HIRED)));

		assertError(() -> service.withdraw(CANDIDATE_ID, APPLICATION_ID),
				HttpStatus.CONFLICT, "APPLICATION_NOT_WITHDRAWABLE");
		verify(historyRepository, never()).save(any());
	}

	@Test
	void withdrawAnotherCandidatesApplicationIsNotFound() {
		when(applicationRepository.findByIdForUpdate(APPLICATION_ID))
				.thenReturn(Optional.of(application(ApplicationStatus.APPLIED)));

		assertError(() -> service.withdraw(OTHER_CANDIDATE_ID, APPLICATION_ID),
				HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND");
	}

	@Test
	void historyOfAnotherCandidatesApplicationIsNotFound() {
		when(applicationRepository.findByIdAndCandidateId(APPLICATION_ID, OTHER_CANDIDATE_ID))
				.thenReturn(Optional.empty());

		assertError(() -> service.history(OTHER_CANDIDATE_ID, APPLICATION_ID),
				HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND");
	}

	private void givenVisibleJob() {
		when(jobRepository.findVisible(JOB_ID, JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(Optional.of(job()));
	}

	private static void assertError(Runnable call, HttpStatus status, String code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, error -> {
			assertThat(error.getStatus()).isEqualTo(status);
			assertThat(error.getCode()).isEqualTo(code);
		});
	}

	private static Job job() {
		Job job = new Job(COMPANY_ID, 2L);
		job.setId(JOB_ID);
		job.setTitle("Lập trình viên Java Backend");
		job.setSlug("lap-trinh-vien-java-backend-1");
		job.setStatus(JobStatus.PUBLISHED);
		job.setExpiresAt(NOW.plusDays(10));
		return job;
	}

	private static Company company() {
		Company company = new Company("Công ty A", "cong-ty-a", "0101010101");
		company.setId(COMPANY_ID);
		return company;
	}

	private static Resume resume() {
		Resume resume = new Resume(CANDIDATE_ID, "cv.pdf", STORAGE_KEY, "application/pdf", 1000, "a".repeat(64));
		resume.setId(RESUME_ID);
		return resume;
	}

	private static Application application(ApplicationStatus status) {
		Application application = new Application(JOB_ID, CANDIDATE_ID, RESUME_ID, STORAGE_KEY, null,
				NOW.minusDays(1));
		application.setId(APPLICATION_ID);
		application.setStatus(status);
		return application;
	}
}
