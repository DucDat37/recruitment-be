package com.example.recruitment.service;

import com.example.recruitment.dto.setting.SystemSettingResponse;
import com.example.recruitment.dto.setting.UpdateSystemSettingRequest;
import com.example.recruitment.entity.SystemSetting;
import com.example.recruitment.entity.enums.SystemSettingKey;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.SystemSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * System settings (UC-47). Only keys in {@link SystemSettingKey} can be read or changed. A key without a row
 * shows its default. Every change is written to the audit log in the same transaction.
 */
@Service
@RequiredArgsConstructor
public class SystemSettingService {

	/** Largest value accepted for an integer setting. */
	static final int MAX_INTEGER_VALUE = 10_000;

	/** Longest text accepted for a text setting. */
	static final int MAX_TEXT_LENGTH = 120;

	private final SystemSettingRepository systemSettingRepository;
	private final AuditLogService auditLogService;

	/** Every whitelisted setting, in the order of the enum. */
	@Transactional(readOnly = true)
	public List<SystemSettingResponse> list() {
		Map<String, SystemSetting> stored = systemSettingRepository.findAll().stream()
				.collect(Collectors.toMap(SystemSetting::getSettingKey, Function.identity()));
		return Arrays.stream(SystemSettingKey.values())
				.map(key -> toResponse(key, stored.get(key.getKey())))
				.toList();
	}

	/** Changes one setting after checking its type and its relation to the other publish-days setting. */
	@Transactional
	public SystemSettingResponse update(Long adminId, String keyName, UpdateSystemSettingRequest request) {
		SystemSettingKey key = SystemSettingKey.fromKey(keyName)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SETTING_NOT_FOUND",
						"Không tìm thấy cấu hình này"));
		Object newValue = validate(key, request.value());
		checkPublishDaysOrder(key, newValue);

		SystemSetting setting = systemSettingRepository.findById(key.getKey()).orElse(null);
		Object oldValue = setting == null ? key.getDefaultValue() : setting.getValue().get("value");
		Map<String, Object> stored = wrap(newValue);
		if (setting == null) {
			setting = new SystemSetting(key.getKey(), stored, adminId);
		} else {
			setting.changeValue(stored, adminId);
		}
		// Flush now: updatedAt is set by @UpdateTimestamp on flush, and the response below must carry it.
		setting = systemSettingRepository.saveAndFlush(setting);

		auditLogService.record(adminId, "SETTING_UPDATED", "SETTING", key.getKey(), changeDetails(oldValue, newValue));
		return toResponse(key, setting);
	}

	/** Returns the stored value of a setting, or its default when no row exists. */
	@Transactional(readOnly = true)
	public Object currentValue(SystemSettingKey key) {
		return systemSettingRepository.findById(key.getKey())
				.map(setting -> setting.getValue().get("value"))
				.orElse(key.getDefaultValue());
	}

	/** The integer value of a setting, or its default when no row exists or the stored value is not a number. */
	@Transactional(readOnly = true)
	public int intValue(SystemSettingKey key) {
		return currentValue(key) instanceof Number number
				? number.intValue()
				: ((Number) key.getDefaultValue()).intValue();
	}

	private static Object validate(SystemSettingKey key, Object value) {
		return switch (key.getValueType()) {
			case TEXT -> validateText(value);
			case INTEGER -> validateInteger(value);
		};
	}

	private static String validateText(Object value) {
		if (!(value instanceof String text) || text.isBlank()) {
			throw invalidValue("Giá trị phải là chuỗi không rỗng");
		}
		String trimmed = text.trim();
		if (trimmed.length() > MAX_TEXT_LENGTH) {
			throw invalidValue("Giá trị tối đa " + MAX_TEXT_LENGTH + " ký tự");
		}
		return trimmed;
	}

	private static Integer validateInteger(Object value) {
		if (!(value instanceof Integer number) || number < 1 || number > MAX_INTEGER_VALUE) {
			throw invalidValue("Giá trị phải là số nguyên từ 1 đến " + MAX_INTEGER_VALUE);
		}
		return number;
	}

	/** The default publish days may not exceed the maximum, and the maximum may not drop below the default. */
	private void checkPublishDaysOrder(SystemSettingKey key, Object newValue) {
		if (key == SystemSettingKey.DEFAULT_JOB_PUBLISH_DAYS) {
			int max = ((Number) currentValue(SystemSettingKey.MAX_JOB_PUBLISH_DAYS)).intValue();
			if (((Number) newValue).intValue() > max) {
				throw invalidValue("Số ngày mặc định không được lớn hơn số ngày tối đa (" + max + ")");
			}
		} else if (key == SystemSettingKey.MAX_JOB_PUBLISH_DAYS) {
			int defaults = ((Number) currentValue(SystemSettingKey.DEFAULT_JOB_PUBLISH_DAYS)).intValue();
			if (((Number) newValue).intValue() < defaults) {
				throw invalidValue("Số ngày tối đa không được nhỏ hơn số ngày mặc định (" + defaults + ")");
			}
		}
	}

	/** Stored as {"value": ...}, the same shape as audit log details. */
	private static Map<String, Object> wrap(Object value) {
		Map<String, Object> stored = new LinkedHashMap<>();
		stored.put("value", value);
		return stored;
	}

	private static Map<String, Object> changeDetails(Object from, Object to) {
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("from", from);
		details.put("to", to);
		return details;
	}

	private static SystemSettingResponse toResponse(SystemSettingKey key, SystemSetting setting) {
		if (setting == null) {
			return new SystemSettingResponse(key.getKey(), key.getValueType(), key.getDefaultValue(), null, null);
		}
		return new SystemSettingResponse(key.getKey(), key.getValueType(), setting.getValue().get("value"),
				setting.getUpdatedAt(), setting.getUpdatedBy());
	}

	private static ApiException invalidValue(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SETTING_VALUE", message);
	}
}
