package com.example.recruitment.dto.company;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.MembershipRole;

import java.time.LocalDateTime;

/**
 * Company as seen by one of its recruiters.
 *
 * @param logoUrl    public URL of the logo; {@code null} when none is set
 * @param reviewNote reason an administrator gave when rejecting or suspending the company; {@code null} otherwise
 * @param myRole     the caller's role in this company
 */
public record CompanyResponse(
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
		MembershipRole myRole
) {

	public static CompanyResponse from(Company company, MembershipRole myRole) {
		return new CompanyResponse(company.getId(), company.getName(), company.getSlug(), company.getTaxCode(),
				company.getDescription(), company.getWebsite(), company.getLogoUrl(), company.getAddress(), company.getIndustry(),
				company.getSizeRange(), company.getStatus(), company.getVerifiedAt(), company.getReviewNote(),
				company.getCreatedAt(), myRole);
	}
}
