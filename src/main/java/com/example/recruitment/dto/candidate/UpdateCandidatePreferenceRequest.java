package com.example.recruitment.dto.candidate;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.RemotePreference;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Payload for creating or replacing the caller's job preferences. Every field is optional: blank text and empty
 * lists are stored as null, a missing currency becomes VND and a missing remote preference becomes ANY.
 */
public record UpdateCandidatePreferenceRequest(
		@Size(max = 180, message = "Vị trí mong muốn tối đa 180 ký tự")
		String desiredTitle,

		@Size(max = 10, message = "Chỉ được chọn tối đa 10 nơi làm việc")
		List<@NotBlank(message = "Nơi làm việc không được để trống")
			 @Size(max = 100, message = "Mỗi nơi làm việc tối đa 100 ký tự") String> preferredLocations,

		@Size(max = 10, message = "Chỉ được chọn tối đa 10 loại hình công việc")
		List<@NotNull(message = "Loại hình công việc không được để trống") EmploymentType> employmentTypes,

		@PositiveOrZero(message = "Mức lương tối thiểu không được âm")
		@Digits(integer = 13, fraction = 2, message = "Mức lương tối thiểu không hợp lệ")
		BigDecimal salaryMin,

		@Pattern(regexp = "(?i)\\s*(VND|USD)?\\s*", message = "Đơn vị tiền tệ chỉ được là VND hoặc USD")
		String salaryCurrency,

		RemotePreference remotePreference
) {
}
