package com.example.recruitment.dto.job;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/** A skill of a job posting as its recruiters see it, weight included. */
public record JobSkillResponse(
		Long skillId,
		String name,
		String category,
		@JsonProperty("isRequired") boolean isRequired,
		BigDecimal weight
) {
}
