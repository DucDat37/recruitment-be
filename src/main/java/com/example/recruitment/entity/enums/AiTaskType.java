package com.example.recruitment.entity.enums;

/**
 * Kind of work in the AI job queue {@code ai_processing_jobs}. Phase 5 uses the two resume tasks, phase 6 adds
 * EMBED_JOB, phase 7 adds MATCH_RESUME and MATCH_JOB. {@code MATCH} comes from the first schema and is not used.
 */
public enum AiTaskType {
	PARSE_RESUME,
	EMBED_RESUME,
	EMBED_JOB,
	MATCH,
	MATCH_RESUME,
	MATCH_JOB
}
