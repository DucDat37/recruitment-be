package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * A candidate's personal profile (UC-12). The primary key is the user id, so a candidate has at most one profile.
 *
 * <p>Implements {@link Persistable} because the id is assigned, not generated. Without it {@code save()} would
 * merge, and two concurrent first saves would silently overwrite each other instead of failing on the primary
 * key.</p>
 */
@Entity
@Table(name = "candidate_profiles")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateProfile implements Persistable<Long> {

	@Id
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "full_name", nullable = false, length = 150)
	private String fullName;

	@Column(length = 200)
	private String headline;

	@Column(length = 30)
	private String phone;

	@Column(length = 250)
	private String address;

	@Column(name = "discoverable", nullable = false)
	private boolean discoverable;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@Transient
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private boolean newEntity = true;

	public CandidateProfile(Long userId, String fullName) {
		this.userId = userId;
		this.fullName = fullName;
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
