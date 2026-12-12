package com.example.recruitment.entity;

import com.example.recruitment.entity.enums.CompanyStatus;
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

/** Employer company (UC-09). A company starts as PENDING until an administrator reviews it (UC-10). */
@Entity
@Table(name = "companies")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Company {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false, unique = true, length = 220)
	private String slug;

	@Column(name = "tax_code", unique = true, length = 30)
	private String taxCode;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(length = 500)
	private String website;

	@Column(name = "logo_key", length = 600)
	private String logoKey;

	/** Public URL of the logo image; {@code null} when none is set. */
	@Column(name = "logo_url", length = 600)
	private String logoUrl;

	@Column(length = 500)
	private String address;

	@Column(length = 120)
	private String industry;

	@Column(name = "size_range", length = 40)
	private String sizeRange;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.ENUM)
	@Column(nullable = false)
	private CompanyStatus status = CompanyStatus.PENDING;

	@Column(name = "verified_at")
	private LocalDateTime verifiedAt;

	@Column(name = "review_note", length = 500)
	private String reviewNote;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public Company(String name, String slug, String taxCode) {
		this.name = name;
		this.slug = slug;
		this.taxCode = taxCode;
	}
}
