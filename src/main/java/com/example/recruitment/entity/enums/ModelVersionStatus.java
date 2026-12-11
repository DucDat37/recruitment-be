package com.example.recruitment.entity.enums;

/**
 * Lifecycle of a model version. A new version starts as DRAFT. Only one version per task may be ACTIVE at a time.
 */
public enum ModelVersionStatus {
	DRAFT,
	ACTIVE,
	RETIRED
}
