package com.example.recruitment.dto.recommendation;

import com.example.recruitment.entity.enums.RecommendationAction;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Payload of a click or a dismissal on a recommended job (UC-32). */
public record RecommendationFeedbackRequest(
		@NotBlank(message = "Vui lòng chọn lượt gợi ý")
		String batchId,

		@NotNull(message = "Vui lòng chọn tin tuyển dụng")
		Long jobId,

		@NotNull(message = "Vui lòng chọn hành động")
		RecommendationAction action
) {
}
