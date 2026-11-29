package com.example.recruitment.common;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Normalizes skill names and aliases into the lookup key used for uniqueness checks and search.
 *
 * <p>Unlike {@link SlugUtils}, symbols are kept so that "C++", "C#" and "C" stay distinct skills.</p>
 */
public final class SkillNormalizer {

	private SkillNormalizer() {
	}

	/**
	 * Removes Vietnamese diacritics, lowercases the text and collapses runs of whitespace.
	 * For example, "  Giao  tiếp " becomes "giao tiep" and "C++" becomes "c++".
	 */
	public static String normalize(String input) {
		String ascii = Normalizer.normalize(input, Normalizer.Form.NFD)
				.replaceAll("\\p{M}+", "")
				// "đ" is a separate letter, not "d" plus a combining mark, so NFD does not strip it
				.replace('đ', 'd')
				.replace('Đ', 'd');
		return ascii.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
	}
}
