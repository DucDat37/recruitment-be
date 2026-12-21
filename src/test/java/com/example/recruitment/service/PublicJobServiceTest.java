package com.example.recruitment.service;

import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.job.JobSearchRequest;
import com.example.recruitment.dto.job.PublicJobDetailResponse;
import com.example.recruitment.dto.job.PublicJobSkillResponse;
import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.JobSkill;
import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.UserRole;
import com.example.recruitment.entity.enums.WorkplaceType;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.JobCategoryRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.JobSearchFilter;
import com.example.recruitment.repository.JobSearchRepository;
import com.example.recruitment.repository.JobSort;
import com.example.recruitment.repository.JobSkillRepository;
import com.example.recruitment.repository.SkillRepository;
import com.example.recruitment.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicJobServiceTest {

	private static final Long JOB_ID = 40L;
	private static final Long COMPANY_ID = 9L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 10, 0);

	@Mock
	private JobRepository jobRepository;

	@Mock
	private JobSearchRepository jobSearchRepository;

	@Mock
	private JobSkillRepository jobSkillRepository;

	@Mock
	private SkillRepository skillRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private JobCategoryRepository categoryRepository;

	@Mock
	private CandidateJobEventRepository eventRepository;

	private PublicJobService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new PublicJobService(jobRepository, jobSearchRepository, jobSkillRepository, skillRepository,
				companyRepository, categoryRepository, eventRepository, clock);
	}

	private static JobSearchRequest search(String keyword, List<Long> skillIds, String location, BigDecimal salaryMin,
										   String currency, Long categoryId, int size) {
		return new JobSearchRequest(keyword, skillIds, location, null, null, null, salaryMin, currency, categoryId, 0,
				size);
	}

	private JobSearchFilter capturedFilter(Pageable expectedPage) {
		ArgumentCaptor<JobSearchFilter> filter = ArgumentCaptor.forClass(JobSearchFilter.class);
		verify(jobSearchRepository).searchPublic(filter.capture(), eq(NOW), eq(expectedPage));
		return filter.getValue();
	}

	private static Job publishedJob() {
		Job job = new Job(COMPANY_ID, 5L);
		job.setId(JOB_ID);
		job.setTitle("Kế toán tổng hợp");
		job.setSlug("ke-toan-tong-hop-40");
		job.setDescription("Lập báo cáo thuế");
		job.setEmploymentType(EmploymentType.FULL_TIME);
		job.setWorkplaceType(WorkplaceType.ONSITE);
		job.setStatus(JobStatus.PUBLISHED);
		job.setPublishedAt(NOW.minusDays(1));
		job.setExpiresAt(NOW.plusDays(29));
		return job;
	}

	private static Company company() {
		Company company = new Company("Công ty A", "cong-ty-a", "0101234567");
		company.setId(COMPANY_ID);
		company.setStatus(CompanyStatus.VERIFIED);
		company.setIndustry("Kế toán");
		company.setReviewNote("internal note");
		return company;
	}

	private static Skill skill(Long id, String name) {
		Skill skill = new Skill(name, name.toLowerCase(), "Kế toán");
		skill.setId(id);
		return skill;
	}

	// ---------- search (UC-27)

	@Test
	void keywordAndLocationAreNormalizedAndEscaped() {
		when(jobSearchRepository.searchPublic(any(), eq(NOW), any())).thenReturn(new PageImpl<>(List.of()));

		service.search(search("  Kế TOÁN  50%_off kế ", null, "Đà Nẵng", null, null, null, 0), JobSort.NEWEST);

		JobSearchFilter filter = capturedFilter(PageRequest.of(0, 20));
		assertThat(filter.keywordPatterns()).containsExactly("%ke%", "%toan%", "%50!%!_off%");
		assertThat(filter.locationPattern()).isEqualTo("%da nang%");
		assertThat(filter.salaryMin()).isNull();
		assertThat(filter.salaryCurrency()).isEqualTo("VND");
		assertThat(filter.categoryIds()).isEmpty();
		assertThat(filter.skillIds()).isEmpty();
	}

	@Test
	void salarySortUsesTheSalaryQuery() {
		when(jobSearchRepository.searchPublicBySalary(any(), eq(NOW), any())).thenReturn(new PageImpl<>(List.of()));

		service.search(search(null, null, null, null, null, null, 20), JobSort.SALARY_DESC);

		verify(jobSearchRepository).searchPublicBySalary(any(), eq(NOW), eq(PageRequest.of(0, 20)));
		verify(jobSearchRepository, never()).searchPublic(any(), any(), any());
	}

	@Test
	void onlyFiveKeywordsAreUsedAndBlankFiltersAreIgnored() {
		when(jobSearchRepository.searchPublic(any(), eq(NOW), any())).thenReturn(new PageImpl<>(List.of()));

		service.search(search("a b c d e f g", null, "   ", null, null, null, 500), JobSort.NEWEST);

		JobSearchFilter filter = capturedFilter(PageRequest.of(0, 50));
		assertThat(filter.keywordPatterns()).containsExactly("%a%", "%b%", "%c%", "%d%", "%e%");
		assertThat(filter.locationPattern()).isNull();
	}

	@Test
	void categoryIncludesChildrenAndSkillIdsAreDeduplicated() {
		when(categoryRepository.findChildIds(3L)).thenReturn(List.of(4L, 5L));
		when(jobSearchRepository.searchPublic(any(), eq(NOW), any())).thenReturn(new PageImpl<>(List.of()));

		service.search(search(null, List.of(7L, 8L, 7L), null, new BigDecimal("15000000"), " usd ", 3L, 10), JobSort.NEWEST);

		JobSearchFilter filter = capturedFilter(PageRequest.of(0, 10));
		assertThat(filter.categoryIds()).containsExactly(3L, 4L, 5L);
		assertThat(filter.skillIds()).containsExactly(7L, 8L);
		assertThat(filter.salaryMin()).isEqualByComparingTo("15000000");
		assertThat(filter.salaryCurrency()).isEqualTo("USD");
	}

	@Test
	void invalidSearchParametersAreRejected() {
		List<JobSearchRequest> invalid = List.of(
				search("x".repeat(101), null, null, null, null, null, 20),
				search(null, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L), null, null, null, null, 20),
				search(null, null, null, null, "EUR", null, 20),
				search(null, null, null, new BigDecimal("-1"), null, null, 20));
		for (JobSearchRequest request : invalid) {
			assertThatThrownBy(() -> service.search(request, JobSort.NEWEST))
					.isInstanceOfSatisfying(ApiException.class, ex -> {
						assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
						assertThat(ex.getCode()).isEqualTo("VALIDATION_ERROR");
					});
		}
		verifyNoInteractions(jobSearchRepository);
	}

	@Test
	void searchResultsShowCompanySummaryAndSkillsWithoutWeight() {
		Job job = publishedJob();
		when(jobSearchRepository.searchPublic(any(), eq(NOW), any())).thenReturn(new PageImpl<>(List.of(job)));
		when(jobSkillRepository.findByJobIdIn(List.of(JOB_ID))).thenReturn(List.of(
				new JobSkill(JOB_ID, 2L, false, new BigDecimal("3.00")),
				new JobSkill(JOB_ID, 1L, true, new BigDecimal("1.00"))));
		when(skillRepository.findAllById(anyCollection())).thenReturn(List.of(skill(1L, "MISA"), skill(2L, "Excel")));
		when(companyRepository.findAllById(anyCollection())).thenReturn(List.of(company()));

		PageResponse<PublicJobSummaryResponse> page = service.search(search(null, null, null, null, null, null, 20), JobSort.NEWEST);

		PublicJobSummaryResponse item = page.items().get(0);
		assertThat(item.title()).isEqualTo("Kế toán tổng hợp");
		assertThat(item.category()).isNull();
		assertThat(item.skills()).extracting(PublicJobSkillResponse::name).containsExactly("MISA", "Excel");
		assertThat(item.company().name()).isEqualTo("Công ty A");
		assertThat(item.company().industry()).isNull();
	}

	// ---------- detail (UC-28)

	private void givenVisibleJob() {
		when(jobRepository.findVisible(JOB_ID, JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(Optional.of(publishedJob()));
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company()));
	}

	@Test
	void hiddenJobIsNotFound() {
		when(jobRepository.findVisible(JOB_ID, JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.getDetail(JOB_ID, new AuthUser(1L, UserRole.CANDIDATE)))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("JOB_NOT_FOUND");
				});
		verifyNoInteractions(eventRepository);
	}

	@Test
	void candidateViewIsRecorded() {
		givenVisibleJob();
		when(eventRepository.existsByCandidateIdAndJobIdAndEventTypeAndOccurredAtAfter(1L, JOB_ID, JobEventType.VIEW,
				NOW.minusMinutes(30))).thenReturn(false);

		PublicJobDetailResponse detail = service.getDetail(JOB_ID, new AuthUser(1L, UserRole.CANDIDATE));

		ArgumentCaptor<CandidateJobEvent> event = ArgumentCaptor.forClass(CandidateJobEvent.class);
		verify(eventRepository).save(event.capture());
		assertThat(event.getValue().getCandidateId()).isEqualTo(1L);
		assertThat(event.getValue().getJobId()).isEqualTo(JOB_ID);
		assertThat(event.getValue().getEventType()).isEqualTo(JobEventType.VIEW);
		assertThat(event.getValue().getOccurredAt()).isEqualTo(NOW);
		assertThat(detail.company().industry()).isEqualTo("Kế toán");
		assertThat(detail.description()).isEqualTo("Lập báo cáo thuế");
	}

	@Test
	void repeatedViewWithinWindowIsNotRecordedAgain() {
		givenVisibleJob();
		when(eventRepository.existsByCandidateIdAndJobIdAndEventTypeAndOccurredAtAfter(1L, JOB_ID, JobEventType.VIEW,
				NOW.minusMinutes(30))).thenReturn(true);

		service.getDetail(JOB_ID, new AuthUser(1L, UserRole.CANDIDATE));

		verify(eventRepository, never()).save(any());
	}

	@Test
	void anonymousAndRecruiterViewsAreNotRecorded() {
		givenVisibleJob();

		service.getDetail(JOB_ID, null);
		service.getDetail(JOB_ID, new AuthUser(2L, UserRole.RECRUITER));

		verifyNoInteractions(eventRepository);
	}
}
