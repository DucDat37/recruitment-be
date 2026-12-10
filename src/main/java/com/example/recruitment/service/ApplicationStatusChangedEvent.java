package com.example.recruitment.service;

import com.example.recruitment.entity.enums.ApplicationStatus;

/**
 * Published when an application is submitted, withdrawn or moved by a recruiter (UC-34, UC-35, UC-37).
 *
 * <p>Phase 8 has no listener. Phase 9 (UC-42) listens with
 * {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} to send notifications, so nothing is
 * sent for a change that rolls back (decision P8-3).</p>
 *
 * @param oldStatus null when the application has just been submitted
 * @param changedBy the user who made the change: the candidate for a submission or withdrawal, the recruiter
 *                  otherwise
 */
public record ApplicationStatusChangedEvent(
		Long applicationId,
		Long jobId,
		Long candidateId,
		ApplicationStatus oldStatus,
		ApplicationStatus newStatus,
		Long changedBy
) {
}
