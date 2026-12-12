package com.example.recruitment.entity.enums;

/**
 * Whether the match score of an application can be shown (decision P8-10).
 *
 * <ul>
 *   <li>READY: the submitted resume has a score for the job with the active MATCHING model.</li>
 *   <li>PENDING: no score yet, for example while the AI worker has not processed the resume or the job.</li>
 *   <li>UNAVAILABLE: the job is closed, paused, expired or its company is no longer VERIFIED, so scores are not
 *   shown (decision Q4 of phase 7).</li>
 * </ul>
 */
public enum MatchStatus {
	READY,
	PENDING,
	UNAVAILABLE
}
