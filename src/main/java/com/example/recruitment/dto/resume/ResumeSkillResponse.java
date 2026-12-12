package com.example.recruitment.dto.resume;

/**
 * A skill of a resume. {@code confidence} (0 to 1) comes from the AI analysis; it is null for skills the candidate
 * added.
 */
public record ResumeSkillResponse(Long skillId, String name, String category, Double confidence) {
}
