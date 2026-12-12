package com.example.recruitment.service;

import com.example.recruitment.dto.recommendation.RecommendationFeedbackRequest;
import com.example.recruitment.entity.CandidateJobEvent;
import com.example.recruitment.entity.RecommendationBatch;
import com.example.recruitment.entity.RecommendationItem;
import com.example.recruitment.entity.RecommendationItemId;
import com.example.recruitment.entity.enums.JobEventType;
import com.example.recruitment.entity.enums.RecommendationAction;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CandidateJobEventRepository;
import com.example.recruitment.repository.RecommendationBatchRepository;
import com.example.recruitment.repository.RecommendationItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

/** The candidate's click or dismissal on a recommended job (UC-32). */
@Service
public class RecommendationFeedbackService {

	private final RecommendationBatchRepository batchRepository;
	private final RecommendationItemRepository itemRepository;
	private final CandidateJobEventRepository eventRepository;
	private final Clock clock;

	@Autowired
	public RecommendationFeedbackService(RecommendationBatchRepository batchRepository,
										 RecommendationItemRepository itemRepository,
										 CandidateJobEventRepository eventRepository) {
		this(batchRepository, itemRepository, eventRepository, Clock.system(RecruiterJobService.ZONE));
	}

	/** For tests: a fixed clock. */
	RecommendationFeedbackService(RecommendationBatchRepository batchRepository,
								  RecommendationItemRepository itemRepository,
								  CandidateJobEventRepository eventRepository, Clock clock) {
		this.batchRepository = batchRepository;
		this.itemRepository = itemRepository;
		this.eventRepository = eventRepository;
		this.clock = clock;
	}

	/**
	 * Records the action as {@code RECOMMEND_CLICK} or {@code RECOMMEND_DISMISS}, with the batch and rank in its
	 * metadata. The same action on the same item of the same batch is recorded once; repeating it still succeeds.
	 * The batch and the job must belong to the candidate, otherwise {@code RECOMMENDATION_NOT_FOUND}.
	 */
	@Transactional
	public void record(Long candidateId, RecommendationFeedbackRequest request) {
		RecommendationBatch batch = batchRepository.findByIdAndCandidateId(request.batchId(), candidateId)
				.orElseThrow(RecommendationFeedbackService::notFound);
		RecommendationItem item = itemRepository.findById(new RecommendationItemId(batch.getId(), request.jobId()))
				.orElseThrow(RecommendationFeedbackService::notFound);

		JobEventType eventType = request.action() == RecommendationAction.CLICK
				? JobEventType.RECOMMEND_CLICK
				: JobEventType.RECOMMEND_DISMISS;
		if (eventRepository.countRecommendationEvents(candidateId, item.getJobId(), eventType.name(), batch.getId())
				> 0) {
			return;
		}
		Map<String, Object> metadata = Map.of("batchId", batch.getId(), "rank", item.getRankNo());
		eventRepository.save(new CandidateJobEvent(candidateId, item.getJobId(), eventType,
				LocalDateTime.now(clock), metadata));
	}

	private static ApiException notFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "RECOMMENDATION_NOT_FOUND",
				"Không tìm thấy lượt gợi ý hoặc tin trong lượt.");
	}
}
