package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.job.ChangeJobStatusRequest;
import com.example.recruitment.dto.job.JobRequest;
import com.example.recruitment.dto.job.JobSkillResponse;
import com.example.recruitment.dto.job.RecruiterJobResponse;
import com.example.recruitment.dto.job.RecruiterJobSummaryResponse;
import com.example.recruitment.dto.job.UpdateJobSkillsRequest;
import com.example.recruitment.dto.job.UpdateJobSkillsRequest.SkillItem;
import com.example.recruitment.entity.AiProcessingJob;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobCategory;
import com.example.recruitment.entity.JobSkill;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.JobStatusAction;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.entity.enums.WorkplaceType;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.AiProcessingJobRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobCategoryRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.JobSkillRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.SkillRepository;
import com.example.recruitment.repository.SystemSettingRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecruiterJobServiceTest {

	private static final Long USER_ID = 5L;
	private static final Long OTHER_USER_ID = 6L;
	private static final Long COMPANY_ID = 9L;
	private static final Long JOB_ID = 40L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 10, 0);

	@Mock
	private JobRepository jobRepository;

	@Mock
	private JobSkillRepository jobSkillRepository;

	@Mock
	private JobSearchRepository jobSearchRepository;

	@Mock
	private RecruiterProfileRepository recruiterProfileRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private JobCategoryRepository categoryRepository;

	@Mock
	private SkillRepository skillRepository;

	@Mock
	private AiProcessingJobRepository aiJobRepository;

	private RecruiterJobService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		// No rows in system_settings, so the defaults apply: 30 days by default, 90 days at most.
		SystemSettingService systemSettings = new SystemSettingService(
				org.mockito.Mockito.mock(SystemSettingRepository.class), org.mockito.Mockito.mock(AuditLogService.class));
		service = new RecruiterJobService(jobRepository, jobSkillRepository, jobSearchRepository,
				recruiterProfileRepository, companyRepository, categoryRepository, skillRepository, aiJobRepository,
				systemSettings, clock, org.mockito.Mockito.mock(org.springframework.context.ApplicationEventPublisher.class));
	}

	// ---------- fixtures

	private RecruiterProfile givenProfile(MembershipRole role) {
		RecruiterProfile profile = new RecruiterProfile(USER_ID, COMPANY_ID, "Nguyễn Văn A", role);
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.of(profile));
		return profile;
	}

	private Company givenCompany(CompanyStatus status) {
		Company company = new Company("Công ty A", "cong-ty-a", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(status);
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
		return company;
	}

	private static Job job(JobStatus status, Long createdBy) {
		Job job = new Job(COMPANY_ID, createdBy);
		job.setId(JOB_ID);
		job.setTitle("Java Backend Developer");
		job.setSlug("java-backend-developer-40");
		job.setDescription("Phát triển API");
		job.setEmploymentType(EmploymentType.FULL_TIME);
		job.setWorkplaceType(WorkplaceType.ONSITE);
		job.setStatus(status);
		return job;
	}

	private Job givenLockedJob(JobStatus status, Long createdBy) {
		Job job = job(status, createdBy);
		when(jobRepository.findByIdForUpdate(JOB_ID)).thenReturn(Optional.of(job));
		return job;
	}

	private static JobRequest request(String title, BigDecimal salaryMin, BigDecimal salaryMax, Long categoryId) {
		return new JobRequest(title, "  Phát triển API cho hệ thống tuyển dụng  ", " Biết Spring Boot ", "  ",
				EmploymentType.FULL_TIME, WorkplaceType.HYBRID, null, null, salaryMin, salaryMax, null,
				" Hà Nội ", null, categoryId);
	}

	private static JobRequest request() {
		return request("Lập trình viên Java", null, null, null);
	}

	private static void assertApiError(ThrowingCallable call, HttpStatus status, String code) {
		assertThatThrownBy(call)
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(status);
					assertThat(ex.getCode()).isEqualTo(code);
				});
	}

	private static ChangeJobStatusRequest action(JobStatusAction action) {
		return new ChangeJobStatusRequest(action, null);
	}

	// ---------- create (UC-23)

	@Test
	void createRequiresRecruiterProfile() {
		when(recruiterProfileRepository.findById(USER_ID)).thenReturn(Optional.empty());

		assertApiError(() -> service.create(USER_ID, request()), HttpStatus.BAD_REQUEST, "RECRUITER_PROFILE_REQUIRED");
		verify(jobRepository, never()).save(any());
	}

	@Test
	void createRefusedWhileCompanySuspended() {
		givenProfile(MembershipRole.MEMBER);
		givenCompany(CompanyStatus.SUSPENDED);

		assertApiError(() -> service.create(USER_ID, request()), HttpStatus.CONFLICT, "COMPANY_SUSPENDED");
	}

	@Test
	void createRejectsSalaryMinAboveMax() {
		givenProfile(MembershipRole.MEMBER);
		givenCompany(CompanyStatus.PENDING);

		assertApiError(() -> service.create(USER_ID, request("Lập trình viên Java", new BigDecimal("30000000"),
				new BigDecimal("20000000"), null)), HttpStatus.BAD_REQUEST, "INVALID_SALARY_RANGE");
	}

	@Test
	void createRejectsUnknownCategory() {
		givenProfile(MembershipRole.MEMBER);
		givenCompany(CompanyStatus.VERIFIED);
		when(categoryRepository.findById(77L)).thenReturn(Optional.empty());

		assertApiError(() -> service.create(USER_ID, request("Lập trình viên Java", null, null, 77L)),
				HttpStatus.BAD_REQUEST, "CATEGORY_NOT_FOUND");
	}

	@Test
	void createSavesDraftWithDefaultsSlugAndSearchText() {
		givenProfile(MembershipRole.MEMBER);
		givenCompany(CompanyStatus.PENDING);
		JobCategory category = new JobCategory("Công nghệ thông tin", "cong-nghe-thong-tin", null);
		category.setId(3L);
		when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));
		when(jobRepository.save(any(Job.class))).thenAnswer(invocation -> {
			Job saved = invocation.getArgument(0);
			saved.setId(JOB_ID);
			return saved;
		});

		RecruiterJobResponse response = service.create(USER_ID,
				request("  Lập trình viên Java  ", new BigDecimal("15000000"), new BigDecimal("25000000"), 3L));

		ArgumentCaptor<Job> saved = ArgumentCaptor.forClass(Job.class);
		verify(jobRepository).save(saved.capture());
		Job job = saved.getValue();
		assertThat(job.getCompanyId()).isEqualTo(COMPANY_ID);
		assertThat(job.getCreatedBy()).isEqualTo(USER_ID);
		assertThat(job.getStatus()).isEqualTo(JobStatus.DRAFT);
		assertThat(job.getTitle()).isEqualTo("Lập trình viên Java");
		assertThat(job.getSlug()).isEqualTo("lap-trinh-vien-java-40");
		assertThat(job.getBenefits()).isNull();
		assertThat(job.getSalaryCurrency()).isEqualTo("VND");
		assertThat(job.getOpenings()).isEqualTo(1);
		assertThat(job.getMinExperienceMonths()).isZero();
		assertThat(job.getSearchText())
				.isEqualTo("lap trinh vien java biet spring boot phat trien api cho he thong tuyen dung cong ty a");
		assertThat(job.getLocationSearch()).isEqualTo("ha noi");

		assertThat(response.status()).isEqualTo(JobStatus.DRAFT);
		assertThat(response.category().slug()).isEqualTo("cong-nghe-thong-tin");
		assertThat(response.createdBy().fullName()).isEqualTo("Nguyễn Văn A");
		assertThat(response.skills()).isEmpty();
	}

	@Test
	void slugFallsBackWhenTitleHasNoLetters() {
		assertThat(RecruiterJobService.slugFor("!!! ???", 12L)).isEqualTo("tin-tuyen-dung-12");
	}

	// ---------- access

	@Test
	void jobOfAnotherCompanyIsNotFound() {
		givenProfile(MembershipRole.OWNER);
		Job job = job(JobStatus.DRAFT, USER_ID);
		Job foreign = new Job(99L, USER_ID);
		foreign.setId(job.getId());
		when(jobRepository.findByIdForUpdate(JOB_ID)).thenReturn(Optional.of(foreign));

		assertApiError(() -> service.update(USER_ID, JOB_ID, request()), HttpStatus.NOT_FOUND, "JOB_NOT_FOUND");
	}

	@Test
	void memberCannotManageColleaguesJob() {
		givenProfile(MembershipRole.MEMBER);
		givenLockedJob(JobStatus.DRAFT, OTHER_USER_ID);

		assertApiError(() -> service.update(USER_ID, JOB_ID, request()), HttpStatus.FORBIDDEN,
				"JOB_PERMISSION_DENIED");
	}

	@Test
	void adminManagesColleaguesJobAndNewTitleChangesSlug() {
		givenProfile(MembershipRole.ADMIN);
		givenCompany(CompanyStatus.VERIFIED);
		Job job = givenLockedJob(JobStatus.PAUSED, OTHER_USER_ID);

		RecruiterJobResponse response = service.update(USER_ID, JOB_ID, request("Kỹ sư Đảm bảo chất lượng", null,
				null, null));

		assertThat(job.getSlug()).isEqualTo("ky-su-dam-bao-chat-luong-40");
		assertThat(job.getLocation()).isEqualTo("Hà Nội");
		assertThat(response.title()).isEqualTo("Kỹ sư Đảm bảo chất lượng");
		verify(aiJobRepository, never()).save(any());
	}

	@Test
	void sameTitleKeepsSlug() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		Job job = givenLockedJob(JobStatus.DRAFT, USER_ID);
		job.setSlug("java-backend-developer-40");

		service.update(USER_ID, JOB_ID, request("Java Backend Developer", null, null, null));

		assertThat(job.getSlug()).isEqualTo("java-backend-developer-40");
	}

	@ParameterizedTest
	@EnumSource(value = JobStatus.class, names = {"PUBLISHED", "CLOSED", "EXPIRED"})
	void onlyDraftOrPausedJobsCanBeEdited(JobStatus status) {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(status, USER_ID);

		assertApiError(() -> service.update(USER_ID, JOB_ID, request()), HttpStatus.CONFLICT, "JOB_NOT_EDITABLE");
	}

	// ---------- skills (UC-24)

	@Test
	void duplicateSkillIdsAreRejected() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);
		UpdateJobSkillsRequest request = new UpdateJobSkillsRequest(List.of(
				new SkillItem(1L, true, null), new SkillItem(1L, false, null)));

		assertApiError(() -> service.updateSkills(USER_ID, JOB_ID, request), HttpStatus.BAD_REQUEST,
				"DUPLICATE_SKILL");
		verify(jobSkillRepository, never()).deleteAllOfJob(any());
	}

	@Test
	void unknownSkillIsRejected() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(skillRepository.findAllById(anyCollection())).thenReturn(List.of(skill(1L, "Java")));

		assertApiError(() -> service.updateSkills(USER_ID, JOB_ID, new UpdateJobSkillsRequest(List.of(
				new SkillItem(1L, null, null), new SkillItem(2L, null, null)))),
				HttpStatus.BAD_REQUEST, "SKILL_NOT_FOUND");
		verify(jobSkillRepository, never()).deleteAllOfJob(any());
	}

	@Test
	void skillsAreReplacedWithDefaults() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.PAUSED, USER_ID);
		when(skillRepository.findAllById(anyCollection()))
				.thenReturn(List.of(skill(1L, "Java"), skill(2L, "Docker"), skill(3L, "MySQL")));

		RecruiterJobResponse response = service.updateSkills(USER_ID, JOB_ID, new UpdateJobSkillsRequest(List.of(
				new SkillItem(2L, false, new BigDecimal("0.5")),
				new SkillItem(1L, null, null),
				new SkillItem(3L, true, new BigDecimal("2")))));

		verify(jobSkillRepository).deleteAllOfJob(JOB_ID);
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<JobSkill>> saved = ArgumentCaptor.forClass(List.class);
		verify(jobSkillRepository).saveAll(saved.capture());
		assertThat(saved.getValue())
				.extracting(JobSkill::getSkillId, JobSkill::isRequired, JobSkill::getWeight)
				.containsExactly(tuple(2L, false, new BigDecimal("0.50")), tuple(1L, true, new BigDecimal("1.00")),
						tuple(3L, true, new BigDecimal("2.00")));
		// Required skills first, heavier first, then by name
		assertThat(response.skills()).extracting(JobSkillResponse::name).containsExactly("MySQL", "Java", "Docker");
		verify(aiJobRepository, never()).save(any());
	}

	@Test
	void emptySkillListRemovesEverySkill() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);

		RecruiterJobResponse response = service.updateSkills(USER_ID, JOB_ID, new UpdateJobSkillsRequest(List.of()));

		verify(jobSkillRepository).deleteAllOfJob(JOB_ID);
		verify(jobSkillRepository, never()).saveAll(anyList());
		assertThat(response.skills()).isEmpty();
	}

	private static Skill skill(Long id, String name) {
		Skill skill = new Skill(name, name.toLowerCase(), "IT");
		skill.setId(id);
		return skill;
	}

	// ---------- status (UC-25)

	@Test
	void publishRequiresVerifiedCompany() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.PENDING);
		givenLockedJob(JobStatus.DRAFT, USER_ID);

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH)),
				HttpStatus.CONFLICT, "COMPANY_NOT_VERIFIED");
	}

	@Test
	void publishRefusedWhileCompanySuspended() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.SUSPENDED);
		givenLockedJob(JobStatus.PAUSED, USER_ID);

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH)),
				HttpStatus.CONFLICT, "COMPANY_SUSPENDED");
	}

	@Test
	void publishRequiresARequiredSkill() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(0L);

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH)),
				HttpStatus.CONFLICT, "JOB_SKILLS_REQUIRED");
		verify(aiJobRepository, never()).save(any());
	}

	@Test
	void publishDraftSetsDatesAndQueuesEmbedJob() {
		givenProfile(MembershipRole.MEMBER);
		givenCompany(CompanyStatus.VERIFIED);
		Job job = givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(2L);
		when(aiJobRepository.existsByJobIdAndTaskTypeAndStatus(JOB_ID, AiTaskType.EMBED_JOB, AiJobStatus.QUEUED))
				.thenReturn(false);

		RecruiterJobResponse response = service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH));

		assertThat(job.getStatus()).isEqualTo(JobStatus.PUBLISHED);
		assertThat(job.getPublishedAt()).isEqualTo(NOW);
		assertThat(job.getExpiresAt()).isEqualTo(NOW.plusDays(30));
		assertThat(response.status()).isEqualTo(JobStatus.PUBLISHED);
		ArgumentCaptor<AiProcessingJob> queued = ArgumentCaptor.forClass(AiProcessingJob.class);
		verify(aiJobRepository).save(queued.capture());
		assertThat(queued.getValue().getJobId()).isEqualTo(JOB_ID);
		assertThat(queued.getValue().getResumeId()).isNull();
		assertThat(queued.getValue().getTaskType()).isEqualTo(AiTaskType.EMBED_JOB);
		assertThat(queued.getValue().getStatus()).isEqualTo(AiJobStatus.QUEUED);
	}

	@Test
	void publishDoesNotQueueWhenEmbedJobIsWaiting() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(1L);
		when(aiJobRepository.existsByJobIdAndTaskTypeAndStatus(JOB_ID, AiTaskType.EMBED_JOB, AiJobStatus.QUEUED))
				.thenReturn(true);

		service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH));

		verify(aiJobRepository, never()).save(any());
	}

	@Test
	void republishPausedJobKeepsFutureExpiryAndFirstPublication() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		Job job = givenLockedJob(JobStatus.PAUSED, USER_ID);
		job.setPublishedAt(NOW.minusDays(10));
		job.setExpiresAt(NOW.plusDays(5));
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(1L);

		service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH));

		assertThat(job.getPublishedAt()).isEqualTo(NOW.minusDays(10));
		assertThat(job.getExpiresAt()).isEqualTo(NOW.plusDays(5));
	}

	@Test
	void republishExpiredJobStartsNewPeriod() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		// Still PUBLISHED in the database, but past its expiry: it counts as EXPIRED
		Job job = givenLockedJob(JobStatus.PUBLISHED, USER_ID);
		job.setExpiresAt(NOW.minusMinutes(1));
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(1L);

		service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH));

		assertThat(job.getStatus()).isEqualTo(JobStatus.PUBLISHED);
		assertThat(job.getExpiresAt()).isEqualTo(NOW.plusDays(30));
	}

	@Test
	void publishUsesRequestedExpiry() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		Job job = givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(1L);

		service.changeStatus(USER_ID, JOB_ID, new ChangeJobStatusRequest(JobStatusAction.PUBLISH, NOW.plusDays(90)));

		assertThat(job.getExpiresAt()).isEqualTo(NOW.plusDays(90));
	}

	@Test
	void publishRejectsExpiryInThePastOrTooFar() {
		givenProfile(MembershipRole.OWNER);
		givenCompany(CompanyStatus.VERIFIED);
		givenLockedJob(JobStatus.DRAFT, USER_ID);
		when(jobSkillRepository.countByJobIdAndRequiredTrue(JOB_ID)).thenReturn(1L);

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID,
						new ChangeJobStatusRequest(JobStatusAction.PUBLISH, NOW.plusDays(90).plusSeconds(1))),
				HttpStatus.BAD_REQUEST, "INVALID_EXPIRES_AT");
		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID,
						new ChangeJobStatusRequest(JobStatusAction.PUBLISH, NOW)),
				HttpStatus.BAD_REQUEST, "INVALID_EXPIRES_AT");
	}

	@ParameterizedTest
	@EnumSource(value = JobStatus.class, names = {"PUBLISHED", "CLOSED"})
	void publishFromWrongStatusIsRefused(JobStatus status) {
		givenProfile(MembershipRole.OWNER);
		Job job = givenLockedJob(status, USER_ID);
		job.setExpiresAt(NOW.plusDays(3));

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PUBLISH)),
				HttpStatus.CONFLICT, "INVALID_JOB_STATUS_TRANSITION");
	}

	@Test
	void pausePublishedJob() {
		givenProfile(MembershipRole.OWNER);
		Job job = givenLockedJob(JobStatus.PUBLISHED, USER_ID);
		job.setExpiresAt(NOW.plusDays(3));

		RecruiterJobResponse response = service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PAUSE));

		assertThat(job.getStatus()).isEqualTo(JobStatus.PAUSED);
		assertThat(response.status()).isEqualTo(JobStatus.PAUSED);
		verify(aiJobRepository, never()).save(any());
	}

	@Test
	void pauseExpiredOrDraftJobIsRefused() {
		givenProfile(MembershipRole.OWNER);
		Job job = givenLockedJob(JobStatus.PUBLISHED, USER_ID);
		job.setExpiresAt(NOW);

		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PAUSE)),
				HttpStatus.CONFLICT, "INVALID_JOB_STATUS_TRANSITION");
		job.setStatus(JobStatus.DRAFT);
		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.PAUSE)),
				HttpStatus.CONFLICT, "INVALID_JOB_STATUS_TRANSITION");
	}

	@Test
	void closeWorksEvenWhileCompanySuspendedButClosedIsFinal() {
		givenProfile(MembershipRole.OWNER);
		Job job = givenLockedJob(JobStatus.DRAFT, USER_ID);

		service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.CLOSE));

		assertThat(job.getStatus()).isEqualTo(JobStatus.CLOSED);
		verify(companyRepository, never()).findById(any());
		assertApiError(() -> service.changeStatus(USER_ID, JOB_ID, action(JobStatusAction.CLOSE)),
				HttpStatus.CONFLICT, "INVALID_JOB_STATUS_TRANSITION");
	}

	// ---------- list (UC-23)

	@Test
	void memberListsOnlyOwnJobs() {
		givenProfile(MembershipRole.MEMBER);
		when(jobSearchRepository.findForRecruiter(eq(COMPANY_ID), eq(USER_ID), eq(null), eq(NOW), any(Pageable.class)))
				.thenReturn(new PageImpl<>(List.of()));

		service.list(USER_ID, null, false, 0, 20);

		verify(jobSearchRepository).findForRecruiter(eq(COMPANY_ID), eq(USER_ID), eq(null), eq(NOW), any(Pageable.class));
	}

	@Test
	void ownerListsCompanyJobsWithEffectiveStatusAndSkillCount() {
		givenProfile(MembershipRole.OWNER);
		Job expired = job(JobStatus.PUBLISHED, OTHER_USER_ID);
		expired.setExpiresAt(NOW.minusDays(1));
		when(jobSearchRepository.findForRecruiter(eq(COMPANY_ID), eq(null), eq(JobStatus.EXPIRED), eq(NOW),
				any(Pageable.class))).thenReturn(new PageImpl<>(List.of(expired)));
		when(jobSkillRepository.findByJobIdIn(List.of(JOB_ID))).thenReturn(List.of(
				new JobSkill(JOB_ID, 1L, true, BigDecimal.ONE), new JobSkill(JOB_ID, 2L, false, BigDecimal.ONE)));
		when(recruiterProfileRepository.findAllById(Set.of(OTHER_USER_ID))).thenReturn(List.of(
				new RecruiterProfile(OTHER_USER_ID, COMPANY_ID, "Trần Thị B", MembershipRole.MEMBER)));

		PageResponse<RecruiterJobSummaryResponse> page = service.list(USER_ID, JobStatus.EXPIRED, false, 0, 500);

		assertThat(page.items()).singleElement().satisfies(item -> {
			assertThat(item.status()).isEqualTo(JobStatus.EXPIRED);
			assertThat(item.skillCount()).isEqualTo(2);
			assertThat(item.createdBy().fullName()).isEqualTo("Trần Thị B");
		});
	}

	@Test
	void ownerCanAskForOwnJobsOnly() {
		givenProfile(MembershipRole.OWNER);
		when(jobSearchRepository.findForRecruiter(eq(COMPANY_ID), eq(USER_ID), eq(JobStatus.DRAFT), eq(NOW),
				any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

		assertThat(service.list(USER_ID, JobStatus.DRAFT, true, 0, 20).items()).isEmpty();
	}
}
