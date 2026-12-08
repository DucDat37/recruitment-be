package com.example.recruitment.dto.job;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Replaces the skill list of a job posting (UC-24). An empty list removes every skill; a job needs at least one
 * required skill only when it is published.
 */
public record UpdateJobSkillsRequest(
		@NotNull(message = "Danh sách kỹ năng không được để trống")
		@Size(max = MAX_SKILLS, message = "Mỗi tin có tối đa 20 kỹ năng")
		List<@NotNull(message = "Kỹ năng không được để trống") @Valid SkillItem> skills
) {

	public static final int MAX_SKILLS = 20;

	/**
	 * @param isRequired true when the skill is a must, false when it is nice to have; missing means true
	 * @param weight     importance for matching, 0.10 to 10.00; missing means 1.00
	 */
	public record SkillItem(
			@NotNull(message = "Mã kỹ năng không được để trống")
			Long skillId,

			@JsonProperty("isRequired")
			Boolean isRequired,

			@DecimalMin(value = "0.10", message = "Trọng số từ 0.10 đến 10.00")
			@DecimalMax(value = "10.00", message = "Trọng số từ 0.10 đến 10.00")
			@Digits(integer = 2, fraction = 2, message = "Trọng số có tối đa 2 chữ số thập phân")
			BigDecimal weight
	) {
	}
}
