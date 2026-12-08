package com.example.recruitment.dto.resume;

import com.example.recruitment.entity.enums.ResumeParseStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * The AI analysis of a resume (UC-22).
 *
 * @param confidence    confidence of the whole extraction, 0 to 1
 * @param analyzedAt    when the extraction was written
 * @param model         the model that produced the extraction
 * @param skills        the official skill list, including the candidate's edits; highest confidence first, skills
 *                      added by the candidate last
 * @param extractedData the {@code extracted_data} document as recruitment-ai wrote it (see
 *                      {@code docs/ai-service-contract.md}); its {@code skills} keep what the analysis found
 */
public record ResumeAnalysisResponse(Long resumeId, ResumeParseStatus parseStatus, Double confidence,
									 LocalDateTime analyzedAt, AnalysisModel model,
									 List<ResumeSkillResponse> skills, Map<String, Object> extractedData) {

	/** Name and version of a {@code model_versions} row, for example {@code qwen3:8b} / {@code prompt-v1}. */
	public record AnalysisModel(String name, String version) {
	}
}
