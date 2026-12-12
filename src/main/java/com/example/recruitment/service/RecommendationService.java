package com.example.recruitment.service;

import com.example.recruitment.dto.job.PublicJobSummaryResponse;
import com.example.recruitment.dto.recommendation.RecommendationItemResponse;
import com.example.recruitment.dto.recommendation.RecommendationListResponse;
import com.example.recruitment.dto.recommendation.RecommendationReason;
import com.example.recruitment.dto.recommendation.RecommendationResumeResponse;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Job recommendations for the candidate's default resume (UC-30, UC-31).
 *
 * <p>Reads the {@code match_results} of the default resume scored by the active MATCHING model. The latest batch is
 * shown while it is fresh. A new batch is written only when it is stale: another model made it, the resume has newer
 * scores, one of its jobs is no longer visible, or the candidate has dismissed one of them. Older batches stay as
 * history.</p>
 *
 * <p>Jobs the candidate has applied to are left out (decision P8-4): a new batch does not take them, and a batch
 * written before the application hides them when it is read. Items keep their stored rank.</p>
 */
@Service
public class RecommendationService {

	/** Most jobs in one batch. */
	static final int MAX_ITEMS = 20;
	/** Pairs below this score are not recommended (contract section 8B, minScore chosen in M7.0). */
	static final BigDecimal MIN_SCORE = new BigDecimal("0.2");
	/** Most matched skill names kept in a reason. */
	static final int MAX_MATCHED_SKILLS = 5;

	private final ResumeRepository resumeRepository;
	private final ModelVersionRepository modelVersionRepository;
	private final MatchResultRepository matchResultRepository;
	private final RecommendationBatchRepository batchRepository;
	private final RecommendationItemRepository itemRepository;
	private final JobRepository jobRepository;
	private final CandidateJobEventRepository eventRepository;
	private final PublicJobService publicJobService;
	private final ApplicationRepository applicationRepository;
	private final Clock clock;

	@Autowired
	public RecommendationService(ResumeRepository resumeRepository, ModelVersionRepository modelVersionRepository,
								 MatchResultRepository matchResultRepository,
								 RecommendationBatchRepository batchRepository,
								 RecommendationItemRepository itemRepository, JobRepository jobRepository,
								 CandidateJobEventRepository eventRepository, PublicJobService publicJobService,
								 ApplicationRepository applicationRepository) {
		this(resumeRepository, modelVersionRepository, matchResultRepository, batchRepository, itemRepository,
				jobRepository, eventRepository, publicJobService, applicationRepository,
				Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	RecommendationService(ResumeRepository resumeRepository, ModelVersionRepository modelVersionRepository,
						  MatchResultRepository matchResultRepository, RecommendationBatchRepository batchRepository,
						  RecommendationItemRepository itemRepository, JobRepository jobRepository,
						  CandidateJobEventRepository eventRepository, PublicJobService publicJobService,
						  ApplicationRepository applicationRepository, Clock clock) {
		this.resumeRepository = resumeRepository;
		this.modelVersionRepository = modelVersionRepository;
		this.matchResultRepository = matchResultRepository;
		this.batchRepository = batchRepository;
		this.itemRepository = itemRepository;
		this.jobRepository = jobRepository;
		this.eventRepository = eventRepository;
		this.publicJobService = publicJobService;
		this.applicationRepository = applicationRepository;
		this.clock = clock;
	}

	/**
	 * The candidate's recommendations (UC-31). Without a processed default resume the request fails with
	 * {@code RESUME_NOT_PROCESSED}. Without match results yet the status is {@code PENDING} and no batch is written.
	 * Otherwise the latest batch is returned, after a new one is written when the latest is stale (UC-30).
	 */
	@Transactional
	public RecommendationListResponse getMine(Long candidateId) {
		// Locking the default resume row makes two concurrent refreshes run one after another, so only one batch is written.
		Resume resume = resumeRepository.findDefaultForUpdate(candidateId)
				.filter(candidate -> candidate.getParseStatus() == ResumeParseStatus.DONE)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "RESUME_NOT_PROCESSED",
						"Chưa có CV mặc định đã phân tích xong."));

		ModelVersion modelVersion = modelVersionRepository.findActiveMatching().orElse(null);
		if (modelVersion == null
				|| !matchResultRepository.existsByResumeIdAndModelVersionId(resume.getId(), modelVersion.getId())) {
			return new RecommendationListResponse(null, null, RecommendationStatus.PENDING, resumeRef(resume),
					List.of());
		}

		LocalDateTime now = now();
		RecommendationBatch batch = batchRepository
				.findFirstByCandidateIdAndResumeIdOrderByGeneratedAtDesc(candidateId, resume.getId())
				.filter(latest -> !isStale(latest, resume, modelVersion, candidateId, now))
				.orElseGet(() -> createBatch(candidateId, resume, modelVersion, now));
		return ready(batch, resume);
	}

	/** Whether the batch must be replaced, using the rules of UC-30 (see the class comment). */
	private boolean isStale(RecommendationBatch batch, Resume resume, ModelVersion modelVersion, Long candidateId,
							LocalDateTime now) {
		if (!modelVersion.getId().equals(batch.getModelVersionId())) {
			return true;
		}
		if (matchResultRepository.existsByResumeIdAndModelVersionIdAndComputedAtAfter(resume.getId(),
				modelVersion.getId(), batch.getGeneratedAt())) {
			return true;
		}
		List<Long> jobIds = itemRepository.findByBatchIdOrderByRankNoAsc(batch.getId()).stream()
				.map(RecommendationItem::getJobId)
				.toList();
		if (jobIds.isEmpty()) {
			return false;
		}
		int visible = jobRepository.findVisibleIds(jobIds, JobStatus.PUBLISHED, now, CompanyStatus.VERIFIED).size();
		return visible < jobIds.size()
				|| eventRepository.existsByCandidateIdAndJobIdInAndEventType(candidateId, jobIds,
				JobEventType.RECOMMEND_DISMISS);
	}

	/** Writes a batch of the best matches that the candidate has not dismissed. An empty batch is valid. */
	private RecommendationBatch createBatch(Long candidateId, Resume resume, ModelVersion modelVersion,
											LocalDateTime now) {
		List<MatchResult> matches = matchResultRepository.findRecommendable(resume.getId(), modelVersion.getId(),
				candidateId, MIN_SCORE, JobStatus.PUBLISHED, CompanyStatus.VERIFIED, JobEventType.RECOMMEND_DISMISS,
				now, PageRequest.of(0, MAX_ITEMS));

		RecommendationBatch batch = RecommendationBatch.create(candidateId, resume.getId(), modelVersion.getId(), now);
		batchRepository.save(batch);
		List<RecommendationItem> items = new ArrayList<>();
		for (int index = 0; index < matches.size(); index++) {
			MatchResult match = matches.get(index);
			items.add(RecommendationItem.create(batch.getId(), match.getJobId(), index + 1, match.getScore(),
					reasonOf(match)));
		}
		itemRepository.saveAll(items);
		return batch;
	}

	/**
	 * Builds the response of a batch. Every job of a fresh batch is visible, so every card can be built. Jobs the
	 * candidate has applied to since the batch was written are hidden (decision P8-4).
	 */
	private RecommendationListResponse ready(RecommendationBatch batch, Resume resume) {
		List<RecommendationItem> items = withoutAppliedJobs(batch.getCandidateId(),
				itemRepository.findByBatchIdOrderByRankNoAsc(batch.getId()));
		Map<Long, Job> jobs = jobRepository.findAllById(items.stream().map(RecommendationItem::getJobId).toList())
				.stream()
				.collect(Collectors.toMap(Job::getId, Function.identity()));
		List<Job> orderedJobs = items.stream().map(item -> jobs.get(item.getJobId())).toList();
		List<PublicJobSummaryResponse> cards = publicJobService.toSummaries(orderedJobs);

		List<RecommendationItemResponse> responses = new ArrayList<>();
		for (int index = 0; index < items.size(); index++) {
			RecommendationItem item = items.get(index);
			responses.add(new RecommendationItemResponse(item.getRankNo(), item.getScore(), cards.get(index),
					item.getReason(), summaryOf(item.getReason())));
		}
		return new RecommendationListResponse(batch.getId(), batch.getGeneratedAt(), RecommendationStatus.READY,
				resumeRef(resume), responses);
	}

	private List<RecommendationItem> withoutAppliedJobs(Long candidateId, List<RecommendationItem> items) {
		if (items.isEmpty()) {
			return items;
		}
		Set<Long> applied = new HashSet<>(applicationRepository.findAppliedJobIds(candidateId,
				items.stream().map(RecommendationItem::getJobId).toList()));
		return applied.isEmpty() ? items : items.stream().filter(item -> !applied.contains(item.getJobId())).toList();
	}

	/**
	 * The reason of a match: the skills in common and the required skills that are missing. Stored with a
	 * recommendation item, and shown to recruiters for an application (RecruiterApplicationService).
	 */
	static RecommendationReason reasonOf(MatchResult match) {
		List<Map<String, Object>> matched = skillEntries(match.getExplanation(), "matchedSkills");
		List<Map<String, Object>> missing = skillEntries(match.getExplanation(), "missingSkills");
		List<String> matchedNames = matched.stream()
				.map(RecommendationService::skillName)
				.limit(MAX_MATCHED_SKILLS)
				.toList();
		List<String> missingRequired = missing.stream()
				.filter(skill -> Boolean.TRUE.equals(skill.get("isRequired")))
				.map(RecommendationService::skillName)
				.toList();
		return new RecommendationReason(match.getSkillScore(), match.getSemanticScore(), matchedNames,
				missingRequired, matched.size(), matched.size() + missing.size());
	}

	/** A short Vietnamese sentence, for example "Khớp 2/3 kỹ năng: Java, Spring Boot. Thiếu kỹ năng bắt buộc: Docker." */
	static String summaryOf(RecommendationReason reason) {
		StringBuilder summary = new StringBuilder("Khớp ")
				.append(reason.matchedCount()).append('/').append(reason.jobSkillCount())
				.append(" kỹ năng: ").append(String.join(", ", reason.matchedSkills())).append('.');
		if (!reason.missingRequiredSkills().isEmpty()) {
			summary.append(" Thiếu kỹ năng bắt buộc: ")
					.append(String.join(", ", reason.missingRequiredSkills())).append('.');
		}
		return summary.toString();
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> skillEntries(Map<String, Object> explanation, String key) {
		Object entries = explanation == null ? null : explanation.get(key);
		if (!(entries instanceof List<?> list)) {
			return List.of();
		}
		return (List<Map<String, Object>>) list;
	}

	private static String skillName(Map<String, Object> skill) {
		return String.valueOf(skill.get("name"));
	}

	private static RecommendationResumeResponse resumeRef(Resume resume) {
		return new RecommendationResumeResponse(resume.getId(), resume.getOriginalFilename());
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}
}
