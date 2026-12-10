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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * One status change of an application (UC-37, UC-38). The first row of every application has no {@code oldStatus}
 * and records the submission itself.
 */
@Entity
@Table(name = "application_status_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApplicationStatusHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "application_id", nullable = false, updatable = false)
	private Long applicationId;

	@Column(name = "changed_by", updatable = false)
	private Long changedBy;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "old_status", updatable = false)
	private ApplicationStatus oldStatus;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "new_status", nullable = false, updatable = false)
	private ApplicationStatus newStatus;

	@Column(columnDefinition = "TEXT", updatable = false)
	private String note;

	@Column(name = "changed_at", nullable = false, updatable = false)
	private LocalDateTime changedAt;

	public ApplicationStatusHistory(Long applicationId, Long changedBy, ApplicationStatus oldStatus,
									ApplicationStatus newStatus, String note, LocalDateTime changedAt) {
		this.applicationId = applicationId;
		this.changedBy = changedBy;
		this.oldStatus = oldStatus;
		this.newStatus = newStatus;
		this.note = note;
		this.changedAt = changedAt;
	}
}
