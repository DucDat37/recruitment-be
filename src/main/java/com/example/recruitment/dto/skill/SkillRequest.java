package com.example.recruitment.dto.skill;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload for creating or updating a skill. The name is normalized on the server, so "java" and "Java"
 * are treated as the same skill.
 *
 * @param category optional free-text group such as "Framework & thư viện"
 */
public record SkillRequest(
		@NotBlank(message = "Tên kỹ năng không được để trống")
		@Size(max = 120, message = "Tên kỹ năng tối đa 120 ký tự")
		String name,

		@Size(max = 80, message = "Nhóm kỹ năng tối đa 80 ký tự")
		String category
) {
}
