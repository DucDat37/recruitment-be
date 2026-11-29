package com.example.recruitment.dto.admin;

import com.example.recruitment.entity.enums.CompanyStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Target review status. {@code reason} is required for REJECTED and SUSPENDED and is checked in the service,
 * because it depends on the target status.
 */
public record UpdateCompanyStatusRequest(
		@NotNull(message = "Trạng thái không được để trống")
		CompanyStatus status,

		@Size(max = 500, message = "Lý do tối đa 500 ký tự")
		String reason
) {
}
