package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.MembershipRole;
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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * Recruiter profile and company membership. The primary key is the user id, so a recruiter belongs to
 * exactly one company.
 *
 * <p>Implements {@link Persistable} because the id is assigned, not generated. Without it
 * {@code save()} would merge, and a concurrent second profile for the same user would silently
 * overwrite the first one instead of failing on the primary key.</p>
 */
@Entity
@Table(name = "recruiter_profiles")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruiterProfile implements Persistable<Long> {

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "full_name", nullable = false, length = 150)
	private String fullName;

	@Column(name = "job_title", length = 120)
	private String jobTitle;

	@Column(length = 30)
	private String phone;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "membership_role", nullable = false)
	private MembershipRole membershipRole;

	@CreationTimestamp
	@Column(name = "joined_at", nullable = false, updatable = false)
	private LocalDateTime joinedAt;

	@Transient
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private boolean newEntity = true;

	public RecruiterProfile(Long userId, Long companyId, String fullName, MembershipRole membershipRole) {
		this.userId = userId;
		this.companyId = companyId;
		this.fullName = fullName;
		this.membershipRole = membershipRole;
	}

	@Override
	public Long getId() {
		return userId;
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
