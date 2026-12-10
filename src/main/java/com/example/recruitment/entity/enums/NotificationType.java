package com.example.recruitment.entity.enums;

/**
 * Kind of an in-app notification, stored as text in {@code notifications.type} (UC-42). Phase 9 sends the first five;
 * the other kinds are added with their phases.
 */
public enum NotificationType {
	APPLICATION_SUBMITTED,
	APPLICATION_WITHDRAWN,
	APPLICATION_STATUS_CHANGED,
	FOLLOWED_COMPANY_NEW_JOB,
	JOB_ALERT
}
