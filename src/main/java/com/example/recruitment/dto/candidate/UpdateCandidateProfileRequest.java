package com.example.recruitment.dto.candidate;

import com.example.recruitment.dto.common.PhoneValidation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for creating or replacing the caller's candidate profile. Blank optional fields are stored as null.
 * A null {@code discoverable} keeps the stored value.
 */
public record UpdateCandidateProfileRequest(
		@NotBlank(message = "Họ tên không được để trống")
		@Size(max = 150, message = "Họ tên tối đa 150 ký tự")
		String fullName,

		@Size(max = 200, message = "Tiêu đề hồ sơ tối đa 200 ký tự")
		String headline,

		@Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
		@Pattern(regexp = PhoneValidation.REGEX, message = PhoneValidation.MESSAGE)
		String phone,

		@Size(max = 250, message = "Địa chỉ tối đa 250 ký tự")
		String address,

		Boolean discoverable
) {
}
