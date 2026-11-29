package com.example.recruitment.dto.admin;

/** The OWNER of a company, as shown to administrators. */
public record CompanyOwnerResponse(
		Long userId,
		String email,
		String fullName,
		String phone
) {
}
