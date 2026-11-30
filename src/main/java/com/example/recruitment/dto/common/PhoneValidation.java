package com.example.recruitment.dto.common;

/**
 * Shared validation for phone numbers in request records. Blank values are allowed and stored as null.
 * Accepts an optional leading "+", then digits, spaces, dots and hyphens (8 to 30 characters in total).
 */
public final class PhoneValidation {

	public static final String REGEX = "\\s*(\\+?[0-9][0-9 .-]{7,28})?\\s*";
	public static final String MESSAGE = "Số điện thoại không hợp lệ";

	private PhoneValidation() {
	}
}
