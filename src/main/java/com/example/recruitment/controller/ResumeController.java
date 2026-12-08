package com.example.recruitment.controller;

import com.example.recruitment.common.ApiResponse;
import com.example.recruitment.common.PageResponse;
import com.example.recruitment.dto.resume.ResumeAnalysisResponse;
import com.example.recruitment.dto.resume.ResumeFileResponse;
import com.example.recruitment.dto.resume.ResumeResponse;
import com.example.recruitment.dto.resume.ResumeUploadResponse;
import com.example.recruitment.dto.resume.UpdateResumeSkillsRequest;
import com.example.recruitment.security.AuthUser;
import com.example.recruitment.service.ResumeAnalysisService;
import com.example.recruitment.service.ResumeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The candidate's resumes (UC-15 to UC-18) and their AI analysis (UC-22). Access is restricted to CANDIDATE by SecurityConfig. */
@RestController
@RequestMapping("/api/candidate/resumes")
@RequiredArgsConstructor
public class ResumeController {

	private final ResumeService resumeService;
	private final ResumeAnalysisService resumeAnalysisService;

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ResumeUploadResponse> upload(@AuthenticationPrincipal AuthUser principal,
													@RequestPart("file") MultipartFile file) {
		ResumeUploadResponse result = resumeService.upload(principal.id(), file);
		String message = result.duplicateOf() == null
				? "Tải CV lên thành công."
				: "Tải CV lên thành công. CV này có nội dung trùng với một CV bạn đã tải trước đó.";
		return ApiResponse.success(result, message);
	}

	@GetMapping
	public ApiResponse<PageResponse<ResumeResponse>> listMine(@AuthenticationPrincipal AuthUser principal,
															  @RequestParam(defaultValue = "0") int page,
															  @RequestParam(defaultValue = "20") int size) {
		return ApiResponse.success(resumeService.listMine(principal.id(), page, size),
				"Lấy danh sách CV thành công.");
	}

	@GetMapping("/{id}/file")
	public ApiResponse<ResumeFileResponse> getFileLink(@AuthenticationPrincipal AuthUser principal,
													   @PathVariable Long id) {
		return ApiResponse.success(resumeService.getFileLink(principal.id(), id), "Lấy đường dẫn xem CV thành công.");
	}

	@PatchMapping("/{id}/default")
	public ApiResponse<ResumeResponse> setDefault(@AuthenticationPrincipal AuthUser principal,
												  @PathVariable Long id) {
		return ApiResponse.success(resumeService.setDefault(principal.id(), id), "Đặt CV mặc định thành công.");
	}

	@GetMapping("/{id}/analysis")
	public ApiResponse<ResumeAnalysisResponse> getAnalysis(@AuthenticationPrincipal AuthUser principal,
														   @PathVariable Long id) {
		return ApiResponse.success(resumeAnalysisService.getAnalysis(principal.id(), id),
				"Lấy kết quả phân tích CV thành công.");
	}

	@PatchMapping("/{id}/skills")
	public ApiResponse<ResumeAnalysisResponse> updateSkills(@AuthenticationPrincipal AuthUser principal,
															@PathVariable Long id,
															@Valid @RequestBody UpdateResumeSkillsRequest request) {
		return ApiResponse.success(resumeAnalysisService.updateSkills(principal.id(), id, request),
				"Cập nhật kỹ năng của CV thành công.");
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser principal, @PathVariable Long id) {
		resumeService.delete(principal.id(), id);
		return ApiResponse.success("Xóa CV thành công.");
	}
}
