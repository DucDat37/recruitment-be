package com.example.recruitment.dto.recruiter;

import com.example.recruitment.dto.common.PhoneValidation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Payload for editing the caller's recruiter profile. Blank optional fields are stored as null. */
public record UpdateRecruiterProfileRequest(
		@NotBlank(message = "Họ tên không được để trống")
		@Size(max = 150, message = "Họ tên tối đa 150 ký tự")
		String fullName,

		@Size(max = 120, message = "Chức danh tối đa 120 ký tự")
		String jobTitle,

		@Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
		@Pattern(regexp = PhoneValidation.REGEX, message = PhoneValidation.MESSAGE)
		String phone
) {
}
