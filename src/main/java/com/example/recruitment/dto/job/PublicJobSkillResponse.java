package com.example.recruitment.dto.job;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A skill of a job posting as candidates see it; the matching weight stays internal. */
public record PublicJobSkillResponse(Long skillId, String name, @JsonProperty("isRequired") boolean isRequired) {
}
