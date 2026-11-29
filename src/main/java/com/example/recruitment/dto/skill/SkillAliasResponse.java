package com.example.recruitment.dto.skill;

import com.example.recruitment.entity.SkillAlias;

public record SkillAliasResponse(
		Long id,
		String alias
) {

	public static SkillAliasResponse from(SkillAlias alias) {
		return new SkillAliasResponse(alias.getId(), alias.getAlias());
	}
}
