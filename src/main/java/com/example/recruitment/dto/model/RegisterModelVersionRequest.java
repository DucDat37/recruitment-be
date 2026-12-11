package com.example.recruitment.dto.model;

import com.example.recruitment.entity.enums.ModelTask;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Body of {@code POST /api/admin/model-versions} (UC-48). A new version starts as DRAFT. */
public record RegisterModelVersionRequest(
		@NotBlank(message = "Tên mô hình không được để trống")
		@Size(max = 120, message = "Tên mô hình tối đa 120 ký tự")
		String modelName,

		@NotBlank(message = "Phiên bản không được để trống")
		@Size(max = 60, message = "Phiên bản tối đa 60 ký tự")
		String version,

		@NotNull(message = "Tác vụ không được để trống")
		ModelTask task,

		@Size(max = 700, message = "Đường dẫn tối đa 700 ký tự")
		String artifactUri,

		@Positive(message = "Số chiều embedding phải lớn hơn 0")
		Integer embeddingDimensions,

		Map<String, Object> metrics
) {
}
