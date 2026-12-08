package com.example.recruitment.dto.resume;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Replaces the skill list of a resume (UC-22). Repeated ids count once; an empty list removes every skill.
 * Candidates do not send a confidence: skills they add get none.
 */
public record UpdateResumeSkillsRequest(
		@NotNull(message = "Danh sách kỹ năng không được để trống")
		@Size(max = MAX_SKILLS, message = "Mỗi CV có tối đa 50 kỹ năng")
		List<@NotNull(message = "Kỹ năng không được để trống") @Valid SkillItem> skills
) {

	public static final int MAX_SKILLS = 50;

	public record SkillItem(@NotNull(message = "Mã kỹ năng không được để trống") Long skillId) {
	}
}
