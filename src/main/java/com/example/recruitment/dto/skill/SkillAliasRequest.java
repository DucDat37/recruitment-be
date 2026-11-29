package com.example.recruitment.dto.skill;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SkillAliasRequest(
		@NotBlank(message = "Bí danh không được để trống")
		@Size(max = 150, message = "Bí danh tối đa 150 ký tự")
		String alias
) {
}
