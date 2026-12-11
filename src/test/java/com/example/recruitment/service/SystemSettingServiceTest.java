package com.example.recruitment.service;

import com.example.recruitment.dto.setting.SystemSettingResponse;
import com.example.recruitment.dto.setting.UpdateSystemSettingRequest;
import com.example.recruitment.entity.SystemSetting;
import com.example.recruitment.entity.enums.SystemSettingKey;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.SystemSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemSettingServiceTest {

	private static final Long ADMIN_ID = 1L;

	@Mock
	private SystemSettingRepository systemSettingRepository;

	@Mock
	private AuditLogService auditLogService;

	@InjectMocks
	private SystemSettingService systemSettingService;

	@Test
	void unknownKeyGives404() {
		assertThatThrownBy(() -> systemSettingService.update(ADMIN_ID, "smtp_password",
				new UpdateSystemSettingRequest("x")))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("SETTING_NOT_FOUND");
				});
	}

	@Test
	void integerSettingRejectsText() {
		assertThatThrownBy(() -> systemSettingService.update(ADMIN_ID, "default_job_publish_days",
				new UpdateSystemSettingRequest("30")))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(ex.getCode()).isEqualTo("INVALID_SETTING_VALUE");
				});
	}

	@Test
	void defaultPublishDaysCannotExceedTheMaximumInUse() {
		// No stored row for the maximum, so the default maximum of 90 applies.
		assertThatThrownBy(() -> systemSettingService.update(ADMIN_ID, "default_job_publish_days",
				new UpdateSystemSettingRequest(120)))
				.isInstanceOfSatisfying(ApiException.class,
						ex -> assertThat(ex.getCode()).isEqualTo("INVALID_SETTING_VALUE"));
	}

	@Test
	void updatingTextStoresTheTrimmedValueAndWritesAnAuditEntry() {
		when(systemSettingRepository.findById("site_name")).thenReturn(Optional.empty());
		when(systemSettingRepository.saveAndFlush(any(SystemSetting.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		SystemSettingResponse response = systemSettingService.update(ADMIN_ID, "site_name",
				new UpdateSystemSettingRequest("  Tuyển dụng  "));

		assertThat(response.key()).isEqualTo("site_name");
		assertThat(response.value()).isEqualTo("Tuyển dụng");
		verify(systemSettingRepository).saveAndFlush(any(SystemSetting.class));
		verify(auditLogService).record(eq(ADMIN_ID), eq("SETTING_UPDATED"), eq("SETTING"), eq("site_name"),
				anyMap());
	}

	@Test
	void intValueReadsTheStoredNumberAndFallsBackToTheDefault() {
		when(systemSettingRepository.findById("max_active_resumes"))
				.thenReturn(Optional.of(new SystemSetting("max_active_resumes", Map.<String, Object>of("value", 3), ADMIN_ID)));
		when(systemSettingRepository.findById("max_resume_file_size_mb")).thenReturn(Optional.empty());

		assertThat(systemSettingService.intValue(SystemSettingKey.MAX_ACTIVE_RESUMES)).isEqualTo(3);
		assertThat(systemSettingService.intValue(SystemSettingKey.MAX_RESUME_FILE_SIZE_MB)).isEqualTo(5);
	}
}
