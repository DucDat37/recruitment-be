package com.example.recruitment.entity.enums;

/**
 * Status of an application, matching {@code applications.status} (UC-34 to UC-38).
 *
 * <p>A recruiter moves an application one step forward along APPLIED, REVIEWING, INTERVIEWING, OFFERED and HIRED,
 * or rejects it from any open status. HIRED, REJECTED and WITHDRAWN are final, and only the candidate withdraws
 * (decision P8-7 in {@code docs/plan-uc-34-38-ung-tuyen.md}).</p>
 */
public enum ApplicationStatus {
	APPLIED,
	REVIEWING,
	INTERVIEWING,
	OFFERED,
	HIRED,
	REJECTED,
	WITHDRAWN;

	/** Whether the application is still in progress, so it can still be withdrawn or moved by the recruiter. */
	public boolean isOpen() {
		return this == APPLIED || this == REVIEWING || this == INTERVIEWING || this == OFFERED;
	}

	/** Whether a recruiter may move an application from this status to {@code target}. */
	public boolean recruiterCanMoveTo(ApplicationStatus target) {
		if (!isOpen() || target == null) {
			return false;
		}
		if (target == REJECTED) {
			return true;
		}
		return switch (this) {
			case APPLIED -> target == REVIEWING;
			case REVIEWING -> target == INTERVIEWING;
			case INTERVIEWING -> target == OFFERED;
			case OFFERED -> target == HIRED;
			default -> false;
		};
	}
}
