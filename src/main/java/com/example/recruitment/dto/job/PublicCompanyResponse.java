package com.example.recruitment.dto.job;

/**
 * The company of a public job posting. Review details (status, tax code, review note) are never shown.
 * The list leaves {@code industry}, {@code sizeRange}, {@code address}, {@code website} and {@code description}
 * null; the detail fills them. {@code logoUrl} is the public URL of the logo, or null.
 */
public record PublicCompanyResponse(
		Long id,
		String name,
		String slug,
		String logoUrl,
		String industry,
		String sizeRange,
		String address,
		String website,
		String description
) {
}
