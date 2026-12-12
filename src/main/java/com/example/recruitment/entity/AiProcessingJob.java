package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.AiJobStatus;
import com.example.recruitment.entity.enums.AiTaskType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A job in the AI queue {@code ai_processing_jobs} (phases 5 and 6). recruitment-be only adds QUEUED jobs; the Python
 * worker recruitment-ai claims them and writes status, attempts, timestamps and error_message. The columns that the
 * worker writes are mapped read-only here, so entity saves never change them. The rules are in
 * {@code docs/ai-service-contract.md}. The admin retry (UC-49) updates these columns with a native query.
 *
 * <p>The id is a UUID assigned here, so the entity implements {@link Persistable}: {@code save()} inserts without
 * a SELECT first. {@code created_at} is left to the database default, as the contract writes queue timestamps on
 * the database side.</p>
 */
@Entity
@Table(name = "ai_processing_jobs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiProcessingJob implements Persistable<String> {

	@Id
	@Column(length = 36)
	private String id;

	@Column(name = "resume_id", updatable = false)
	private Long resumeId;

	@Column(name = "job_id", updatable = false)
	private Long jobId;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "task_type", nullable = false, updatable = false)
	private AiTaskType taskType;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private AiJobStatus status;

	@Column(nullable = false, insertable = false, updatable = false)
	private int attempts;

	@Column(name = "max_attempts", nullable = false, insertable = false, updatable = false)
	private int maxAttempts;

	@Column(name = "error_message", columnDefinition = "TEXT", insertable = false, updatable = false)
	private String errorMessage;

	@Column(name = "created_at", insertable = false, updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "started_at", insertable = false, updatable = false)
	private LocalDateTime startedAt;

	@Column(name = "completed_at", insertable = false, updatable = false)
	private LocalDateTime completedAt;

	@Transient
	@Getter(AccessLevel.NONE)
	private boolean newEntity = true;

	private AiProcessingJob(String id, Long resumeId, Long jobId, AiTaskType taskType) {
		this.id = id;
		this.resumeId = resumeId;
		this.jobId = jobId;
		this.taskType = taskType;
		this.status = AiJobStatus.QUEUED;
	}

	/** A new QUEUED job for one resume, with a random UUID id. */
	public static AiProcessingJob queued(Long resumeId, AiTaskType taskType) {
		return new AiProcessingJob(UUID.randomUUID().toString(), resumeId, null, taskType);
	}

	/** A new QUEUED {@code EMBED_JOB} for one job posting (UC-25), with a random UUID id. */
	public static AiProcessingJob queuedForJob(Long jobId) {
		return new AiProcessingJob(UUID.randomUUID().toString(), null, jobId, AiTaskType.EMBED_JOB);
	}

	@Override
	public boolean isNew() {
		return newEntity;
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		this.newEntity = false;
	}
}
