package com.example.recruitment.entity.enums;

/** State of a job in {@code ai_processing_jobs}. recruitment-be only creates QUEUED jobs; the worker moves them on. */
public enum AiJobStatus {
	QUEUED,
	RUNNING,
	SUCCEEDED,
	FAILED
}
