package com.example.recruitment.dto.job;

import com.example.recruitment.entity.enums.EmploymentType;
import com.example.recruitment.entity.enums.ExperienceLevel;
import com.example.recruitment.entity.enums.WorkplaceType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Content of a job posting, used both to create one (UC-23) and to replace it. Blank optional text is stored as
 * null; a missing currency becomes VND, missing {@code minExperienceMonths} 0 and missing {@code openings} 1.
 * Salaries are monthly; leaving both empty means "negotiable".
 */
public record JobRequest(
		@NotBlank(message = "Tiêu đề không được để trống")
		@Size(min = 5, max = 200, message = "Tiêu đề từ 5 đến 200 ký tự")
		String title,

		@NotBlank(message = "Mô tả công việc không được để trống")
		@Size(max = 10000, message = "Mô tả công việc tối đa 10000 ký tự")
		String description,

		@Size(max = 10000, message = "Yêu cầu ứng viên tối đa 10000 ký tự")
		String requirements,

		@Size(max = 5000, message = "Quyền lợi tối đa 5000 ký tự")
		String benefits,

		@NotNull(message = "Loại hình công việc không được để trống")
		EmploymentType employmentType,

		@NotNull(message = "Hình thức làm việc không được để trống")
		WorkplaceType workplaceType,

		ExperienceLevel experienceLevel,

		@Min(value = 0, message = "Số tháng kinh nghiệm không được âm")
		@Max(value = 600, message = "Số tháng kinh nghiệm tối đa 600")
		Integer minExperienceMonths,

		@PositiveOrZero(message = "Mức lương tối thiểu không được âm")
		@Digits(integer = 13, fraction = 2, message = "Mức lương tối thiểu không hợp lệ")
		BigDecimal salaryMin,

		@PositiveOrZero(message = "Mức lương tối đa không được âm")
		@Digits(integer = 13, fraction = 2, message = "Mức lương tối đa không hợp lệ")
		BigDecimal salaryMax,

		@Pattern(regexp = "(?i)\\s*(VND|USD)?\\s*", message = "Đơn vị tiền tệ chỉ được là VND hoặc USD")
		String salaryCurrency,

		@Size(max = 250, message = "Địa điểm tối đa 250 ký tự")
		String location,

		@Min(value = 1, message = "Số lượng tuyển tối thiểu là 1")
		@Max(value = 1000, message = "Số lượng tuyển tối đa 1000")
		Integer openings,

		Long categoryId
) {
}
