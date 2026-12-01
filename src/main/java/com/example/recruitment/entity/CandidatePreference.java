package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.RemotePreference;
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
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A candidate's job preferences (UC-13), keyed by the candidate's user id. A candidate does not need a profile
 * to save preferences.
 *
 * <p>Employment types are stored as enum names in a JSON array; the service converts them to
 * {@link com.example.recruitment.entity.enums.EmploymentType}. Implements {@link Persistable} for the same reason
 * as {@link CandidateProfile}.</p>
 */
@Entity
@Table(name = "candidate_preferences")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidatePreference implements Persistable<Long> {

	public static final String DEFAULT_CURRENCY = "VND";

	@Id
	@Column(name = "candidate_id")
	private Long candidateId;

	@Column(name = "desired_title", length = 180)
	private String desiredTitle;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "preferred_locations")
	private List<String> preferredLocations;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "employment_types")
	private List<String> employmentTypes;

	@Column(name = "salary_min", precision = 15, scale = 2)
	private BigDecimal salaryMin;

	@Column(name = "salary_currency", nullable = false, length = 3)
	private String salaryCurrency = DEFAULT_CURRENCY;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "remote_preference", nullable = false)
	private RemotePreference remotePreference = RemotePreference.ANY;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@Transient
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private boolean newEntity = true;

	public CandidatePreference(Long candidateId) {
		this.candidateId = candidateId;
	}

	@Override
	public Long getId() {
		return candidateId;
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
