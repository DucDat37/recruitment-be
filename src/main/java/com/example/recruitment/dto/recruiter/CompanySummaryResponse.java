package com.example.recruitment.dto.recruiter;

import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.enums.CompanyStatus;

/** Short view of a company, shown to recruiters in profiles and join requests. */
public record CompanySummaryResponse(
		Long id,
		String name,
		String slug,
		String taxCode,
		String industry,
		String address,
		String sizeRange,
		CompanyStatus status,
		String logoUrl
) {

	/** {@code logoUrl} is the public URL of the logo, or {@code null} (UC-09). */
	public static CompanySummaryResponse from(Company company) {
		return new CompanySummaryResponse(company.getId(), company.getName(), company.getSlug(), company.getTaxCode(),
				company.getIndustry(), company.getAddress(), company.getSizeRange(), company.getStatus(), company.getLogoUrl());
	}
}
