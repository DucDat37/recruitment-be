package com.example.recruitment.entity.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * Whitelist of system settings (UC-47). Only these keys can be read or changed through the admin API.
 * Each key has a value type and a default, used when no row exists in {@code system_settings}.
 */
public enum SystemSettingKey {

	SITE_NAME("site_name", ValueType.TEXT, "Recruitment System"),
	DEFAULT_JOB_PUBLISH_DAYS("default_job_publish_days", ValueType.INTEGER, 30),
	MAX_JOB_PUBLISH_DAYS("max_job_publish_days", ValueType.INTEGER, 90),
	MAX_RESUME_FILE_SIZE_MB("max_resume_file_size_mb", ValueType.INTEGER, 5),
	MAX_ACTIVE_RESUMES("max_active_resumes", ValueType.INTEGER, 10);

	/** Type of value a setting accepts. */
	public enum ValueType {
		TEXT,
		INTEGER
	}

	private final String key;
	private final ValueType valueType;
	private final Object defaultValue;

	SystemSettingKey(String key, ValueType valueType, Object defaultValue) {
		this.key = key;
		this.valueType = valueType;
		this.defaultValue = defaultValue;
	}

	/** The key as stored in {@code system_settings.setting_key}. */
	public String getKey() {
		return key;
	}

	public ValueType getValueType() {
		return valueType;
	}

	public Object getDefaultValue() {
		return defaultValue;
	}

	/** The whitelisted setting with this key, or empty when the key is not whitelisted. */
	public static Optional<SystemSettingKey> fromKey(String key) {
		return Arrays.stream(values())
				.filter(setting -> setting.key.equals(key))
				.findFirst();
	}
}
