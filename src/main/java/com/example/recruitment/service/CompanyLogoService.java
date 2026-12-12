package com.example.recruitment.service;

import com.example.recruitment.common.ImageUploadValidator;
import com.example.recruitment.dto.company.CompanyResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Logo of a recruiter's company (UC-09). Only OWNER and ADMIN may change it, the same rule as the company details.
 *
 * <p>The new image is uploaded first, then saved. The old image is deleted only after the save succeeds, and the
 * new one is deleted if the save fails.</p>
 */
@Service
@RequiredArgsConstructor
public class CompanyLogoService {

	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyRepository companyRepository;
	private final CloudinaryStorageService storageService;

	/**
	 * Replaces the company logo with the uploaded image.
	 *
	 * @throws ApiException 400 INVALID_IMAGE_FILE or FILE_TOO_LARGE for an unusable file; 404 COMPANY_NOT_FOUND;
	 *                      403 COMPANY_PERMISSION_DENIED for a MEMBER; 409 COMPANY_SUSPENDED
	 */
	public CompanyResponse updateLogo(Long userId, MultipartFile file) {
		byte[] content = ImageUploadValidator.read(file);
		RecruiterProfile profile = recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Bạn chưa thuộc công ty nào"));
		if (!profile.getMembershipRole().canManageCompany()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "COMPANY_PERMISSION_DENIED",
					"Chỉ chủ sở hữu hoặc quản trị viên của công ty mới được đổi logo");
		}
		Company company = companyRepository.findById(profile.getCompanyId())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
		if (company.getStatus() == CompanyStatus.SUSPENDED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_SUSPENDED",
					"Công ty đang bị tạm ngưng nên không thể đổi logo");
		}

		String oldKey = company.getLogoKey();
		// A new public id on every upload, so the CDN never serves the old picture under the new URL.
		CloudinaryStorageService.StoredImage stored = storageService.uploadImage(content,
				"companies/" + company.getId() + "/logo-" + UUID.randomUUID());
		company.setLogoKey(stored.publicId());
		company.setLogoUrl(stored.url());
		try {
			companyRepository.save(company);
		} catch (RuntimeException ex) {
			storageService.deleteImageQuietly(stored.publicId());
			throw ex;
		}
		storageService.deleteImageQuietly(oldKey);
		return CompanyResponse.from(company, profile.getMembershipRole());
	}
}
