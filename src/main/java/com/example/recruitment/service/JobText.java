package com.example.recruitment.service;

import com.example.recruitment.common.SkillNormalizer;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Normalized text for job search (Q19 of the phase 6 plan): written to {@code jobs.search_text} and
 * {@code jobs.location_search}, and applied to search input, so that "Kế toán" and "ke toan" match on any collation.
 */
final class JobText {

	private JobText() {
	}

	/** Title, requirements, description and company name in normalized form, separated by single spaces. */
	static String searchText(String title, String requirements, String description,
							 String companyName) {
		return SkillNormalizer.normalize(Stream.of(title, requirements, description, companyName)
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" ")));
	}

	/** The normalized text, or null when the input is null or blank. */
	static String normalizeOrNull(String text) {
		if (text == null) {
			return null;
		}
		String normalized = SkillNormalizer.normalize(text);
		return normalized.isEmpty() ? null : normalized;
	}

	/** A LIKE pattern matching any text that contains {@code normalized}, escaped with "!". */
	static String containsPattern(String normalized) {
		return "%" + normalized.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
	}
}
