package com.example.recruitment.dto.ai;

/**
 * Result of retrying every failed task.
 *
 * @param retried   tasks put back in the queue
 * @param remaining failed tasks beyond the per-call limit, not touched
 */
public record AiJobBulkRetryResponse(int retried, long remaining) {
}
