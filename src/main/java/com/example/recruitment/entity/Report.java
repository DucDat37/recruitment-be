package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.ReportStatus;
import com.example.recruitment.entity.enums.ReportTargetType;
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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * A report of a job, a company or a user, submitted by a signed-in user (UC-44) and handled by an administrator
 * (UC-45). The table has a unique key on (reporter, target type, target), so one user reports one target once.
 */
@Entity
@Table(name = "reports")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "reporter_id", nullable = false, updatable = false)
	private Long reporterId;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "target_type", nullable = false, updatable = false)
	private ReportTargetType targetType;

	/** Polymorphic reference: no foreign key, existence is checked by ReportService. */
	@Column(name = "target_id", nullable = false, updatable = false)
	private Long targetId;

	@Column(nullable = false, length = 120)
	private String reason;

	@Column(columnDefinition = "TEXT")
	private String details;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private ReportStatus status;

	@Column(name = "reviewed_by")
	private Long reviewedBy;

	@Column(name = "admin_note", columnDefinition = "TEXT")
	private String adminNote;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "resolved_at")
	private LocalDateTime resolvedAt;

	public Report(Long reporterId, ReportTargetType targetType, Long targetId, String reason, String details) {
		this.reporterId = reporterId;
		this.targetType = targetType;
		this.targetId = targetId;
		this.reason = reason;
		this.details = details;
		this.status = ReportStatus.OPEN;
	}

	/** Records the administrator's decision. The caller writes the audit entry in the same transaction. */
	public void resolve(ReportStatus newStatus, Long adminId, String note, LocalDateTime now) {
		this.status = newStatus;
		this.reviewedBy = adminId;
		this.adminNote = note;
		this.resolvedAt = now;
	}
}
