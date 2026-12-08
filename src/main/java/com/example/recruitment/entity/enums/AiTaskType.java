package com.example.recruitment.entity.enums;

/** Kind of work in the AI job queue {@code ai_processing_jobs}. Phase 5 uses the two resume tasks, phase 6 adds EMBED_JOB. */
public enum AiTaskType {
	PARSE_RESUME,
	EMBED_RESUME,
	EMBED_JOB,
	MATCH
}
