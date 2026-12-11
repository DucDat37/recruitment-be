package com.example.recruitment.dto.model;

import com.example.recruitment.entity.enums.ModelVersionStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PATCH /api/admin/model-versions/{id}/status} (UC-48). Only ACTIVE and RETIRED are accepted; the
 * service rejects DRAFT.
 */
public record UpdateModelVersionStatusRequest(
		@NotNull(message = "Trạng thái không được để trống")
		ModelVersionStatus status
) {
}
