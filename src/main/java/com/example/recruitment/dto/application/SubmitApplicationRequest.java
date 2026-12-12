package com.example.recruitment.dto.application;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A candidate applying to a job with one of their active resumes (UC-34). A blank cover letter is stored as null. */
public record SubmitApplicationRequest(
		@NotNull(message = "Vui lòng chọn tin tuyển dụng")
		Long jobId,

		@NotNull(message = "Vui lòng chọn CV để nộp")
		Long resumeId,

		@Size(max = 5000, message = "Thư giới thiệu tối đa 5000 ký tự")
		String coverLetter
) {
}
