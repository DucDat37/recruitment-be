package com.example.recruitment.dto.setting;

import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PUT /api/admin/settings/{key}} (UC-47). The value is read as a plain JSON value (text or number);
 * its type is checked against the whitelist in the service.
 */
public record UpdateSystemSettingRequest(
		@NotNull(message = "Giá trị không được để trống")
		Object value
) {
}
