package com.example.recruitment.dto.recruiter;

import com.example.recruitment.dto.common.PhoneValidation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for asking to join a company. The recruiter's details are stored on the request, because the
 * recruiter profile is created only once the request is approved.
 */
public record CreateJoinRequestRequest(
		@NotNull(message = "Vui lòng chọn công ty")
		Long companyId,

		@NotBlank(message = "Họ tên không được để trống")
		@Size(max = 150, message = "Họ tên tối đa 150 ký tự")
		String fullName,

		@Size(max = 120, message = "Chức danh tối đa 120 ký tự")
		String jobTitle,

		@Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
		@Pattern(regexp = PhoneValidation.REGEX, message = PhoneValidation.MESSAGE)
		String phone,

		@Size(max = 500, message = "Lời nhắn tối đa 500 ký tự")
		String message
) {
}
