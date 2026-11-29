package com.example.recruitment.dto.skill;

import com.example.recruitment.entity.Skill;
import com.example.recruitment.entity.SkillAlias;

import java.util.List;

public record SkillResponse(
		Long id,
		String name,
		String category,
		List<SkillAliasResponse> aliases
) {

	public static SkillResponse from(Skill skill, List<SkillAlias> aliases) {
		return new SkillResponse(skill.getId(), skill.getName(), skill.getCategory(),
				aliases.stream().map(SkillAliasResponse::from).toList());
	}
}
