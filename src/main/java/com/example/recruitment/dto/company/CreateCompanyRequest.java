package com.example.recruitment.dto.company;

import com.example.recruitment.dto.common.PhoneValidation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Payload for registering a company. It also creates the caller's recruiter profile as OWNER,
 * so it carries the recruiter's own {@code fullName}, {@code jobTitle} and {@code phone}.
 * Blank optional fields are stored as null.
 */
public record CreateCompanyRequest(
		@NotBlank(message = "Tên công ty không được để trống")
		@Size(max = 200, message = "Tên công ty tối đa 200 ký tự")
		String name,

		@NotBlank(message = "Mã số thuế không được để trống")
		@Pattern(regexp = CompanyValidation.TAX_CODE_REGEX, message = CompanyValidation.TAX_CODE_MESSAGE)
		String taxCode,

		@Size(max = 10000, message = "Mô tả tối đa 10000 ký tự")
		String description,

		@Size(max = 500, message = "Website tối đa 500 ký tự")
		String website,

		@Size(max = 120, message = "Lĩnh vực tối đa 120 ký tự")
		String industry,

		@Pattern(regexp = CompanyValidation.SIZE_RANGE_REGEX, message = CompanyValidation.SIZE_RANGE_MESSAGE)
		String sizeRange,

		@Size(max = 500, message = "Địa chỉ tối đa 500 ký tự")
		String address,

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
