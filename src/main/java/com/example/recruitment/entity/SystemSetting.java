package com.example.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * A row of {@code system_settings} (UC-47). The key must be one of {@link com.example.recruitment.entity.enums.SystemSettingKey}.
 * The JSON column holds {@code {"value": ...}}, the same shape as audit log details.
 */
@Entity
@Table(name = "system_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SystemSetting {

	@Id
	@Column(name = "setting_key", length = 120)
	private String settingKey;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private Map<String, Object> value;

	@Column(name = "updated_by")
	private Long updatedBy;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	public SystemSetting(String settingKey, Map<String, Object> value, Long updatedBy) {
		this.settingKey = settingKey;
		this.value = value;
		this.updatedBy = updatedBy;
	}

	/** Replaces the stored value and records who changed it. */
	public void changeValue(Map<String, Object> newValue, Long adminId) {
		this.value = newValue;
		this.updatedBy = adminId;
	}
}
