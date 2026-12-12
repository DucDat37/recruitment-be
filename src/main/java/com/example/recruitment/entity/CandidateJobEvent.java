package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.JobEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * A candidate's interaction with a job, kept for recommendations and evaluation (phases 7, 9, 11). Phase 6 writes
 * {@code VIEW} (UC-28). Phase 7 writes {@code RECOMMEND_CLICK} and {@code RECOMMEND_DISMISS} (UC-32), with
 * {@code metadata} = {@code {batchId, rank}}. Other events keep {@code metadata} NULL.
 */
@Entity
@Table(name = "candidate_job_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateJobEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "candidate_id", nullable = false, updatable = false)
	private Long candidateId;

	@Column(name = "job_id", nullable = false, updatable = false)
	private Long jobId;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "event_type", nullable = false, updatable = false)
	private JobEventType eventType;

	@Column(name = "occurred_at", nullable = false, updatable = false)
	private LocalDateTime occurredAt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private Map<String, Object> metadata;

	public CandidateJobEvent(Long candidateId, Long jobId, JobEventType eventType, LocalDateTime occurredAt) {
		this(candidateId, jobId, eventType, occurredAt, null);
	}

	public CandidateJobEvent(Long candidateId, Long jobId, JobEventType eventType, LocalDateTime occurredAt,
							 Map<String, Object> metadata) {
		this.candidateId = candidateId;
		this.jobId = jobId;
		this.eventType = eventType;
		this.occurredAt = occurredAt;
		this.metadata = metadata;
	}
}
