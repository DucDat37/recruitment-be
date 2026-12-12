package com.example.recruitment.dto.admin;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.CompanyStatus;

import java.time.LocalDateTime;

/**
 * Company as seen by an administrator.
 *
 * @param logoUrl     public URL of the logo; {@code null} when none is set
 * @param owner       the company's OWNER, or {@code null} if it has none
 * @param memberCount number of recruiters in the company, including the owner
 */
public record AdminCompanyResponse(
		Long id,
		String name,
		String slug,
		String taxCode,
		String description,
		String website,
		String logoUrl,
		String address,
		String industry,
		String sizeRange,
		CompanyStatus status,
		LocalDateTime verifiedAt,
		String reviewNote,
		LocalDateTime createdAt,
		LocalDateTime updatedAt,
		CompanyOwnerResponse owner,
		long memberCount
) {

	public static AdminCompanyResponse from(Company company, CompanyOwnerResponse owner, long memberCount) {
		return new AdminCompanyResponse(company.getId(), company.getName(), company.getSlug(), company.getTaxCode(),
				company.getDescription(), company.getWebsite(), company.getLogoUrl(), company.getAddress(), company.getIndustry(),
				company.getSizeRange(), company.getStatus(), company.getVerifiedAt(), company.getReviewNote(),
				company.getCreatedAt(), company.getUpdatedAt(), owner, memberCount);
	}
}
