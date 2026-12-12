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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationFeedbackServiceTest {

	private static final Long CANDIDATE_ID = 21L;
	private static final Long JOB_ID = 41L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 10, 0);

	@Mock
	private RecommendationBatchRepository batchRepository;

	@Mock
	private RecommendationItemRepository itemRepository;

	@Mock
	private CandidateJobEventRepository eventRepository;

	private RecommendationFeedbackService service;
	private RecommendationBatch batch;
	private RecommendationItem item;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new RecommendationFeedbackService(batchRepository, itemRepository, eventRepository, clock);
		batch = RecommendationBatch.create(CANDIDATE_ID, 31L, 11L, NOW.minusHours(1));
		item = RecommendationItem.create(batch.getId(), JOB_ID, 3, new BigDecimal("0.70000"), null);
	}

	@Test
	void clickIsRecordedWithBatchAndRank() {
		when(batchRepository.findByIdAndCandidateId(batch.getId(), CANDIDATE_ID)).thenReturn(Optional.of(batch));
		when(itemRepository.findById(new RecommendationItemId(batch.getId(), JOB_ID))).thenReturn(Optional.of(item));
		when(eventRepository.countRecommendationEvents(CANDIDATE_ID, JOB_ID, "RECOMMEND_CLICK", batch.getId()))
				.thenReturn(0L);

		service.record(CANDIDATE_ID, new RecommendationFeedbackRequest(batch.getId(), JOB_ID,
				RecommendationAction.CLICK));

		ArgumentCaptor<CandidateJobEvent> captor = ArgumentCaptor.forClass(CandidateJobEvent.class);
		verify(eventRepository).save(captor.capture());
		assertThat(captor.getValue().getEventType()).isEqualTo(JobEventType.RECOMMEND_CLICK);
		assertThat(captor.getValue().getJobId()).isEqualTo(JOB_ID);
		assertThat(captor.getValue().getMetadata()).containsEntry("batchId", batch.getId()).containsEntry("rank", 3);
	}

	@Test
	void dismissIsRecordedAsRecommendDismiss() {
		when(batchRepository.findByIdAndCandidateId(batch.getId(), CANDIDATE_ID)).thenReturn(Optional.of(batch));
		when(itemRepository.findById(new RecommendationItemId(batch.getId(), JOB_ID))).thenReturn(Optional.of(item));
		when(eventRepository.countRecommendationEvents(CANDIDATE_ID, JOB_ID, "RECOMMEND_DISMISS", batch.getId()))
				.thenReturn(0L);

		service.record(CANDIDATE_ID, new RecommendationFeedbackRequest(batch.getId(), JOB_ID,
				RecommendationAction.DISMISS));

		ArgumentCaptor<CandidateJobEvent> captor = ArgumentCaptor.forClass(CandidateJobEvent.class);
		verify(eventRepository).save(captor.capture());
		assertThat(captor.getValue().getEventType()).isEqualTo(JobEventType.RECOMMEND_DISMISS);
	}

	@Test
	void repeatedActionIsNotRecordedAgain() {
		when(batchRepository.findByIdAndCandidateId(batch.getId(), CANDIDATE_ID)).thenReturn(Optional.of(batch));
		when(itemRepository.findById(new RecommendationItemId(batch.getId(), JOB_ID))).thenReturn(Optional.of(item));
		when(eventRepository.countRecommendationEvents(CANDIDATE_ID, JOB_ID, "RECOMMEND_CLICK", batch.getId()))
				.thenReturn(1L);

		service.record(CANDIDATE_ID, new RecommendationFeedbackRequest(batch.getId(), JOB_ID,
				RecommendationAction.CLICK));

		verify(eventRepository, never()).save(any(CandidateJobEvent.class));
	}

	@Test
	void batchOfAnotherCandidateIsNotFound() {
		when(batchRepository.findByIdAndCandidateId(batch.getId(), CANDIDATE_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.record(CANDIDATE_ID, new RecommendationFeedbackRequest(batch.getId(),
				JOB_ID, RecommendationAction.CLICK)))
				.isInstanceOfSatisfying(ApiException.class, error -> {
					assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(error.getCode()).isEqualTo("RECOMMENDATION_NOT_FOUND");
				});
		verify(eventRepository, never()).save(any(CandidateJobEvent.class));
	}
}
