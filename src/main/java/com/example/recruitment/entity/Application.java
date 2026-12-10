package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.ApplicationStatus;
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
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * A candidate's application to a job (UC-34 to UC-38). The UNIQUE key (job_id, candidate_id) stays after a
 * withdrawal, so a candidate applies to a job at most once (decision P8-8).
 *
 * <p>{@code resumeSnapshotKey} is the storage key of the submitted resume. Resume files are never changed in place
 * and a file used by an application is never deleted, so the key keeps pointing at the submitted content (contract
 * section 9B).</p>
 */
@Entity
@Table(name = "applications")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Application {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "job_id", nullable = false, updatable = false)
	private Long jobId;

	@Column(name = "candidate_id", nullable = false, updatable = false)
	private Long candidateId;

	@Column(name = "resume_id", updatable = false)
	private Long resumeId;

	@Column(name = "resume_snapshot_key", nullable = false, updatable = false, length = 700)
	private String resumeSnapshotKey;

	@Column(name = "cover_letter", columnDefinition = "TEXT", updatable = false)
	private String coverLetter;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private ApplicationStatus status = ApplicationStatus.APPLIED;

	@Column(name = "applied_at", nullable = false, updatable = false)
	private LocalDateTime appliedAt;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public Application(Long jobId, Long candidateId, Long resumeId, String resumeSnapshotKey, String coverLetter,
					   LocalDateTime appliedAt) {
		this.jobId = jobId;
		this.candidateId = candidateId;
		this.resumeId = resumeId;
		this.resumeSnapshotKey = resumeSnapshotKey;
		this.coverLetter = coverLetter;
		this.appliedAt = appliedAt;
		this.updatedAt = appliedAt;
	}
}
