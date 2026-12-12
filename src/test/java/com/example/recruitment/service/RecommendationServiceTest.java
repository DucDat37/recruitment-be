package com.example.recruitment.service;

import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.dto.recommendation.RecommendationItemResponse;
import com.example.recruitment.dto.recommendation.RecommendationListResponse;
import com.example.recruitment.dto.recommendation.RecommendationReason;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.MatchResult;
import com.example.recruitment.entity.ModelVersion;
import com.example.recruitment.entity.RecommendationBatch;
import com.example.recruitment.entity.RecommendationItem;
import com.example.recruitment.entity.Resume;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.RecommendationStatus;
import com.example.recruitment.entity.enums.ResumeParseStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.ApplicationRepository;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.JobRepository;
import com.example.recruitment.repository.MatchResultRepository;
import com.example.recruitment.repository.ModelVersionRepository;
import com.example.recruitment.repository.RecommendationBatchRepository;
import com.example.recruitment.repository.RecommendationItemRepository;
import com.example.recruitment.repository.ResumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

	private static final Long CANDIDATE_ID = 21L;
	private static final Long RESUME_ID = 31L;
	private static final Long MODEL_VERSION_ID = 11L;
	private static final Long JOB_ID = 41L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 10, 0);

	@Mock
	private ResumeRepository resumeRepository;

	@Mock
	private ModelVersionRepository modelVersionRepository;

	@Mock
	private MatchResultRepository matchResultRepository;

	@Mock
	private RecommendationBatchRepository batchRepository;

	@Mock
	private RecommendationItemRepository itemRepository;

	@Mock
	private JobRepository jobRepository;

	@Mock
	private CandidateJobEventRepository eventRepository;

	@Mock
	private PublicJobService publicJobService;

	@Mock
	private ApplicationRepository applicationRepository;

	private RecommendationService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new RecommendationService(resumeRepository, modelVersionRepository, matchResultRepository,
				batchRepository, itemRepository, jobRepository, eventRepository, publicJobService,
				applicationRepository, clock);
	}

	@Test
	void getMineWithoutProcessedDefaultResumeIsRejected() {
		Resume pending = processedResume();
		pending.setParseStatus(ResumeParseStatus.PENDING);
		when(resumeRepository.findDefaultForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(pending));

		assertThatThrownBy(() -> service.getMine(CANDIDATE_ID))
				.isInstanceOfSatisfying(ApiException.class, error -> {
					assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(error.getCode()).isEqualTo("RESUME_NOT_PROCESSED");
				});
	}

	@Test
	void getMineIsPendingUntilTheResumeHasMatchResults() {
		when(resumeRepository.findDefaultForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(processedResume()));
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.of(matchingVersion()));
		when(matchResultRepository.existsByResumeIdAndModelVersionId(RESUME_ID, MODEL_VERSION_ID)).thenReturn(false);

		RecommendationListResponse response = service.getMine(CANDIDATE_ID);

		assertThat(response.status()).isEqualTo(RecommendationStatus.PENDING);
		assertThat(response.batchId()).isNull();
		assertThat(response.items()).isEmpty();
		assertThat(response.resume().id()).isEqualTo(RESUME_ID);
		verify(batchRepository, never()).save(any(RecommendationBatch.class));
	}

	@Test
	void freshBatchIsReturnedWithoutWritingANewOne() {
		RecommendationBatch batch = RecommendationBatch.create(CANDIDATE_ID, RESUME_ID, MODEL_VERSION_ID,
				NOW.minusHours(1));
		RecommendationItem item = RecommendationItem.create(batch.getId(), JOB_ID, 1, new BigDecimal("0.81000"),
				new RecommendationReason(new BigDecimal("0.50000"), new BigDecimal("0.84000"),
						List.of("Java", "Spring Boot"), List.of("Docker"), 2, 3));
		Job job = publishedJob();
		when(resumeRepository.findDefaultForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(processedResume()));
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.of(matchingVersion()));
		when(matchResultRepository.existsByResumeIdAndModelVersionId(RESUME_ID, MODEL_VERSION_ID)).thenReturn(true);
		when(batchRepository.findFirstByCandidateIdAndResumeIdOrderByGeneratedAtDesc(CANDIDATE_ID, RESUME_ID))
				.thenReturn(Optional.of(batch));
		when(itemRepository.findByBatchIdOrderByRankNoAsc(batch.getId())).thenReturn(List.of(item));
		when(jobRepository.findVisibleIds(List.of(JOB_ID), JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(List.of(JOB_ID));
		when(jobRepository.findAllById(List.of(JOB_ID))).thenReturn(List.of(job));
		when(publicJobService.toSummaries(List.of(job))).thenReturn(List.of(card(JOB_ID)));

		RecommendationListResponse response = service.getMine(CANDIDATE_ID);

		assertThat(response.status()).isEqualTo(RecommendationStatus.READY);
		assertThat(response.batchId()).isEqualTo(batch.getId());
		RecommendationItemResponse first = response.items().get(0);
		assertThat(first.rank()).isEqualTo(1);
		assertThat(first.job().id()).isEqualTo(JOB_ID);
		assertThat(first.summary())
				.isEqualTo("Khớp 2/3 kỹ năng: Java, Spring Boot. Thiếu kỹ năng bắt buộc: Docker.");
		verify(batchRepository, never()).save(any(RecommendationBatch.class));
	}

	@Test
	void batchOlderThanNewScoresIsReplacedByTheBestMatches() {
		RecommendationBatch oldBatch = RecommendationBatch.create(CANDIDATE_ID, RESUME_ID, MODEL_VERSION_ID,
				NOW.minusDays(1));
		Job job = publishedJob();
		MatchResult match = match(JOB_ID, "0.81000", "0.50000",
				List.of(skill("Java", true), skill("Spring Boot", false)), List.of(skill("Docker", true)));
		when(resumeRepository.findDefaultForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(processedResume()));
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.of(matchingVersion()));
		when(matchResultRepository.existsByResumeIdAndModelVersionId(RESUME_ID, MODEL_VERSION_ID)).thenReturn(true);
		when(batchRepository.findFirstByCandidateIdAndResumeIdOrderByGeneratedAtDesc(CANDIDATE_ID, RESUME_ID))
				.thenReturn(Optional.of(oldBatch));
		when(matchResultRepository.existsByResumeIdAndModelVersionIdAndComputedAtAfter(RESUME_ID, MODEL_VERSION_ID,
				oldBatch.getGeneratedAt())).thenReturn(true);
		when(matchResultRepository.findRecommendable(RESUME_ID, MODEL_VERSION_ID, CANDIDATE_ID,
				RecommendationService.MIN_SCORE, JobStatus.PUBLISHED, CompanyStatus.VERIFIED,
				JobEventType.RECOMMEND_DISMISS, NOW, PageRequest.of(0, RecommendationService.MAX_ITEMS)))
				.thenReturn(List.of(match));
		List<RecommendationItem> persisted = new ArrayList<>();
		when(batchRepository.save(any(RecommendationBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(itemRepository.saveAll(anyList())).thenAnswer(invocation -> {
			persisted.addAll(invocation.getArgument(0));
			return invocation.getArgument(0);
		});
		when(itemRepository.findByBatchIdOrderByRankNoAsc(any())).thenReturn(persisted);
		when(jobRepository.findAllById(List.of(JOB_ID))).thenReturn(List.of(job));
		when(publicJobService.toSummaries(List.of(job))).thenReturn(List.of(card(JOB_ID)));

		RecommendationListResponse response = service.getMine(CANDIDATE_ID);

		assertThat(response.status()).isEqualTo(RecommendationStatus.READY);
		assertThat(response.batchId()).isNotEqualTo(oldBatch.getId());
		assertThat(response.items()).hasSize(1);
		RecommendationReason reason = response.items().get(0).reason();
		assertThat(reason.matchedSkills()).containsExactly("Java", "Spring Boot");
		assertThat(reason.missingRequiredSkills()).containsExactly("Docker");
		assertThat(reason.matchedCount()).isEqualTo(2);
		assertThat(reason.jobSkillCount()).isEqualTo(3);
		verify(batchRepository).save(any(RecommendationBatch.class));
	}

	@Test
	void batchWithADismissedJobIsReplacedWithoutIt() {
		RecommendationBatch oldBatch = RecommendationBatch.create(CANDIDATE_ID, RESUME_ID, MODEL_VERSION_ID,
				NOW.minusDays(1));
		RecommendationItem oldItem = RecommendationItem.create(oldBatch.getId(), JOB_ID, 1,
				new BigDecimal("0.81000"), null);
		List<RecommendationItem> persisted = new ArrayList<>();
		when(resumeRepository.findDefaultForUpdate(CANDIDATE_ID)).thenReturn(Optional.of(processedResume()));
		when(modelVersionRepository.findActiveMatching()).thenReturn(Optional.of(matchingVersion()));
		when(matchResultRepository.existsByResumeIdAndModelVersionId(RESUME_ID, MODEL_VERSION_ID)).thenReturn(true);
		when(batchRepository.findFirstByCandidateIdAndResumeIdOrderByGeneratedAtDesc(CANDIDATE_ID, RESUME_ID))
				.thenReturn(Optional.of(oldBatch));
		when(itemRepository.findByBatchIdOrderByRankNoAsc(any())).thenAnswer(invocation ->
				oldBatch.getId().equals(invocation.getArgument(0)) ? List.of(oldItem) : persisted);
		when(jobRepository.findVisibleIds(List.of(JOB_ID), JobStatus.PUBLISHED, NOW, CompanyStatus.VERIFIED))
				.thenReturn(List.of(JOB_ID));
		when(eventRepository.existsByCandidateIdAndJobIdInAndEventType(CANDIDATE_ID, List.of(JOB_ID),
				JobEventType.RECOMMEND_DISMISS)).thenReturn(true);
		when(matchResultRepository.findRecommendable(RESUME_ID, MODEL_VERSION_ID, CANDIDATE_ID,
				RecommendationService.MIN_SCORE, JobStatus.PUBLISHED, CompanyStatus.VERIFIED,
				JobEventType.RECOMMEND_DISMISS, NOW, PageRequest.of(0, RecommendationService.MAX_ITEMS)))
				.thenReturn(List.of());
		when(batchRepository.save(any(RecommendationBatch.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(itemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

		RecommendationListResponse response = service.getMine(CANDIDATE_ID);

		assertThat(response.status()).isEqualTo(RecommendationStatus.READY);
		assertThat(response.batchId()).isNotEqualTo(oldBatch.getId());
		assertThat(response.items()).isEmpty();
		verify(batchRepository).save(any(RecommendationBatch.class));
	}

	@Test
	void summaryNamesTheMissingRequiredSkills() {
		RecommendationReason reason = new RecommendationReason(new BigDecimal("0.50000"), null,
				List.of("Java", "Spring Boot"), List.of("Docker"), 2, 3);

		assertThat(RecommendationService.summaryOf(reason))
				.isEqualTo("Khớp 2/3 kỹ năng: Java, Spring Boot. Thiếu kỹ năng bắt buộc: Docker.");
	}

	@Test
	void summaryOmitsTheMissingPartWhenNoRequiredSkillIsMissing() {
		RecommendationReason reason = new RecommendationReason(new BigDecimal("0.50000"), null,
				List.of("React"), List.of(), 1, 2);

		assertThat(RecommendationService.summaryOf(reason)).isEqualTo("Khớp 1/2 kỹ năng: React.");
	}

	private static Resume processedResume() {
		Resume resume = new Resume(CANDIDATE_ID, "cv-java.pdf", "resumes/21/cv-java.pdf", "application/pdf", 100,
				"sha");
		resume.setId(RESUME_ID);
		resume.setDefaultResume(true);
		resume.setParseStatus(ResumeParseStatus.DONE);
		return resume;
	}

	private static ModelVersion matchingVersion() {
		return new ModelVersion(MODEL_VERSION_ID, "skill-semantic", "1");
	}

	private static Job publishedJob() {
		Job job = new Job(5L, 6L);
		job.setId(JOB_ID);
		job.setTitle("Java Backend");
		job.setStatus(JobStatus.PUBLISHED);
		job.setPublishedAt(NOW.minusDays(1));
		job.setExpiresAt(NOW.plusDays(10));
		return job;
	}

	private static PublicJobSummaryResponse card(Long jobId) {
		return new PublicJobSummaryResponse(jobId, "java-backend", "Java Backend", null, null, null, 0, null, null,
				"VND", "Hà Nội", NOW, NOW.plusDays(10), null, List.of(), null);
	}

	private static Map<String, Object> skill(String name, boolean required) {
		return Map.of("name", name, "isRequired", required);
	}

	private static MatchResult match(Long jobId, String score, String skillScore,
									 List<Map<String, Object>> matched, List<Map<String, Object>> missing) {
		Map<String, Object> explanation = Map.of("matchedSkills", matched, "missingSkills", missing);
		return new MatchResult(RESUME_ID, jobId, MODEL_VERSION_ID, new BigDecimal(score), new BigDecimal("0.80000"),
				new BigDecimal(skillScore), explanation, NOW.minusHours(2));
	}
}
