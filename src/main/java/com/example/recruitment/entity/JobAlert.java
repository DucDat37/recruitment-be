package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.JobAlertFrequency;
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

/** A saved search of a candidate that reports new matching jobs (UC-41). */
@Entity
@Table(name = "job_alerts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobAlert {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "candidate_id", nullable = false, updatable = false)
	private Long candidateId;

	@Setter
	@Column(nullable = false, length = 120)
	private String name;

	@Setter
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private JobAlertFilters filters;

	@Setter
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private JobAlertFrequency frequency;

	@Setter
	@Column(nullable = false)
	private boolean enabled;

	/** When the alert was last checked, or null if it was never checked (decision P9-12). */
	@Setter
	@Column(name = "last_checked_at")
	private LocalDateTime lastCheckedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Setter
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public JobAlert(Long candidateId, String name, JobAlertFilters filters, JobAlertFrequency frequency,
					LocalDateTime now) {
		this.candidateId = candidateId;
		this.name = name;
		this.filters = filters;
		this.frequency = frequency;
		this.enabled = true;
		this.lastCheckedAt = now;
		this.createdAt = now;
		this.updatedAt = now;
	}
}
