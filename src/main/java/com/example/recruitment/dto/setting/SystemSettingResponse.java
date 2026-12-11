package com.example.recruitment.dto.setting;

import com.example.recruitment.entity.enums.SystemSettingKey;

import java.time.LocalDateTime;

/**
 * One whitelisted setting. {@code value} is the stored value, or the default when the setting was never changed.
 * {@code updatedAt} and {@code updatedBy} are null in that case.
 */
public record SystemSettingResponse(
		String key,
		SystemSettingKey.ValueType valueType,
		Object value,
		LocalDateTime updatedAt,
		Long updatedBy
) {
}
