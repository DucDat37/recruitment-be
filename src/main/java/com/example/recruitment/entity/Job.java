package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.entity.enums.WorkplaceType;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A job posting (UC-23 to UC-28). It belongs to the company of the recruiter who created it.
 *
 * <p>{@code searchText} and {@code locationSearch} (V9) hold the title, requirements, description and location in
 * the normalized form of {@code SkillNormalizer}, so that keyword search works the same on MySQL and TiDB whatever
 * the column collation. The service rewrites them on every save.</p>
 */
@Entity
@Table(name = "jobs")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Job {

	public static final String DEFAULT_CURRENCY = "VND";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "company_id", nullable = false, updatable = false)
	private Long companyId;

	@Column(name = "created_by", nullable = false, updatable = false)
	private Long createdBy;

	@Column(name = "category_id")
	private Long categoryId;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(nullable = false, unique = true, length = 240)
	private String slug;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String description;

	@Column(columnDefinition = "TEXT")
	private String requirements;

	@Column(columnDefinition = "TEXT")
	private String benefits;

	@Column(name = "search_text", columnDefinition = "MEDIUMTEXT")
	private String searchText;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "employment_type", nullable = false)
	private EmploymentType employmentType;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "workplace_type", nullable = false)
	private WorkplaceType workplaceType;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(name = "experience_level")
	private ExperienceLevel experienceLevel;

	@Column(name = "min_experience_months", nullable = false)
	private int minExperienceMonths;

	@Column(name = "salary_min", precision = 15, scale = 2)
	private BigDecimal salaryMin;

	@Column(name = "salary_max", precision = 15, scale = 2)
	private BigDecimal salaryMax;

	@Column(name = "salary_currency", nullable = false, length = 3)
	private String salaryCurrency = DEFAULT_CURRENCY;

	@Column(length = 250)
	private String location;

	@Column(name = "location_search", length = 250)
	private String locationSearch;

	@Column(nullable = false)
	private int openings = 1;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private JobStatus status = JobStatus.DRAFT;

	@Column(name = "published_at")
	private LocalDateTime publishedAt;

	@Column(name = "expires_at")
	private LocalDateTime expiresAt;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public Job(Long companyId, Long createdBy) {
		this.companyId = companyId;
		this.createdBy = createdBy;
	}

	/** The status as users see it: a PUBLISHED job past its {@code expiresAt} is EXPIRED. */
	public JobStatus effectiveStatus(LocalDateTime now) {
		if (status == JobStatus.PUBLISHED && expiresAt != null && !expiresAt.isAfter(now)) {
			return JobStatus.EXPIRED;
		}
		return status;
	}
}
