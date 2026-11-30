package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.JoinRequestStatus;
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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * A recruiter's request to join an existing company (UC-11). The column {@code pending_user_id} is generated
 * by the database (see V6) to enforce one pending request per user, so it is not mapped here.
 */
@Entity
@Table(name = "company_join_requests")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CompanyJoinRequest {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false)
	private Long companyId;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "full_name", nullable = false, length = 150)
	private String fullName;

	@Column(name = "job_title", length = 120)
	private String jobTitle;

	@Column(length = 30)
	private String phone;

	@Column(length = 500)
	private String message;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private JoinRequestStatus status = JoinRequestStatus.PENDING;

	@Column(name = "review_note", length = 500)
	private String reviewNote;

	@Column(name = "reviewed_by")
	private Long reviewedBy;

	@Column(name = "reviewed_at")
	private LocalDateTime reviewedAt;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public CompanyJoinRequest(Long companyId, Long userId, String fullName, String jobTitle, String phone,
							  String message) {
		this.companyId = companyId;
		this.userId = userId;
		this.fullName = fullName;
		this.jobTitle = jobTitle;
		this.phone = phone;
		this.message = message;
	}
}
