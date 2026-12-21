package com.example.recruitment.service;

import com.example.recruitment.common.SlugUtils;
import com.example.recruitment.dto.company.CompanyResponse;
import com.example.recruitment.dto.company.CreateCompanyRequest;
import com.example.recruitment.dto.company.UpdateCompanyRequest;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyJoinRequestRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Company registration and management for recruiters (UC-09).
 *
 * <p>A recruiter belongs to at most one company. Registering a company also creates the caller's
 * recruiter profile as OWNER, in the same transaction.</p>
 */
@Service
@RequiredArgsConstructor
public class CompanyService {

	/** Column length of companies.slug. */
	static final int SLUG_MAX_LENGTH = 220;
	/** Leaves room for a "-NNN" suffix when the base slug is already taken. */
	private static final int SLUG_BASE_MAX_LENGTH = SLUG_MAX_LENGTH - 10;

	private final CompanyRepository companyRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyJoinRequestRepository companyJoinRequestRepository;
	private final JobSearchIndexer jobSearchIndexer;

	/** Creates a PENDING company and makes the caller its OWNER. */
	@Transactional
	public CompanyResponse create(Long userId, CreateCompanyRequest request) {
		if (recruiterProfileRepository.existsById(userId)) {
			throw new ApiException(HttpStatus.CONFLICT, "ALREADY_IN_COMPANY",
					"Bạn đã thuộc một công ty nên không thể tạo công ty mới");
		}
		String name = request.name().trim();
		String taxCode = request.taxCode().trim();
		if (companyRepository.existsByTaxCode(taxCode)) {
			throw taxCodeTaken();
		}

		// A pending request to join another company is void once the user owns a company (UC-11).
		companyJoinRequestRepository.updateStatusByUser(userId, JoinRequestStatus.PENDING,
				JoinRequestStatus.CANCELLED, LocalDateTime.now());

		Company company = new Company(name, uniqueSlug(name, null), taxCode);
		applyDetails(company, request.description(), request.website(), request.industry(),
				request.sizeRange(), request.address());
		company = companyRepository.save(company);

		RecruiterProfile owner = new RecruiterProfile(userId, company.getId(), request.fullName().trim(),
				MembershipRole.OWNER);
		owner.setJobTitle(trimToNull(request.jobTitle()));
		owner.setPhone(trimToNull(request.phone()));
		recruiterProfileRepository.save(owner);

		return CompanyResponse.from(company, MembershipRole.OWNER);
	}

	/** Returns the caller's company together with their role in it. */
	@Transactional(readOnly = true)
	public CompanyResponse getMine(Long userId) {
		RecruiterProfile profile = findProfile(userId);
		return CompanyResponse.from(findCompany(profile.getCompanyId()), profile.getMembershipRole());
	}

	/**
	 * Replaces the caller's company details. Only OWNER and ADMIN may edit, and a SUSPENDED company is frozen.
	 *
	 * <p>Status after the edit: a REJECTED company goes back to PENDING so it is reviewed again. A VERIFIED
	 * company goes back to PENDING only when its name or tax code changes, since those are what the
	 * administrator checked. Other edits keep the current status.</p>
	 */
	@Transactional
	public CompanyResponse updateMine(Long userId, UpdateCompanyRequest request) {
		RecruiterProfile profile = findProfile(userId);
		if (!profile.getMembershipRole().canManageCompany()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "COMPANY_PERMISSION_DENIED",
					"Chỉ chủ sở hữu hoặc quản trị viên của công ty mới được sửa thông tin công ty");
		}
		Company company = findCompany(profile.getCompanyId());
		if (company.getStatus() == CompanyStatus.SUSPENDED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_SUSPENDED",
					"Công ty đang bị tạm ngưng nên không thể sửa thông tin");
		}

		String name = request.name().trim();
		String taxCode = request.taxCode().trim();
		boolean nameChanged = !name.equals(company.getName());
		boolean taxCodeChanged = !taxCode.equals(company.getTaxCode());
		if (taxCodeChanged && companyRepository.existsByTaxCodeAndIdNot(taxCode, company.getId())) {
			throw taxCodeTaken();
		}

		if (nameChanged) {
			company.setName(name);
			company.setSlug(uniqueSlug(name, company.getId()));
		}
		company.setTaxCode(taxCode);
		applyDetails(company, request.description(), request.website(), request.industry(),
				request.sizeRange(), request.address());

		if (company.getStatus() == CompanyStatus.REJECTED
				|| (company.getStatus() == CompanyStatus.VERIFIED && (nameChanged || taxCodeChanged))) {
			company.setStatus(CompanyStatus.PENDING);
			company.setVerifiedAt(null);
			company.setReviewNote(null);
		}
		if (nameChanged) {
			jobSearchIndexer.reindexCompany(company.getId());
		}
		return CompanyResponse.from(company, profile.getMembershipRole());
	}

	private static void applyDetails(Company company, String description, String website, String industry,
									 String sizeRange, String address) {
		company.setDescription(trimToNull(description));
		company.setWebsite(trimToNull(website));
		company.setIndustry(trimToNull(industry));
		company.setSizeRange(trimToNull(sizeRange));
		company.setAddress(trimToNull(address));
	}

	/**
	 * Generates a slug from the name and appends "-2", "-3"... until it is unique.
	 *
	 * @param selfId id of the company being updated, so its own current slug does not count as taken
	 */
	private String uniqueSlug(String name, Long selfId) {
		String base = SlugUtils.toSlug(name, SLUG_BASE_MAX_LENGTH);
		if (base.isEmpty()) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COMPANY_NAME",
					"Tên công ty phải chứa ít nhất một chữ cái hoặc chữ số");
		}
		String slug = base;
		for (int suffix = 2; isSlugTaken(slug, selfId); suffix++) {
			slug = base + "-" + suffix;
		}
		return slug;
	}

	private boolean isSlugTaken(String slug, Long selfId) {
		return selfId == null ? companyRepository.existsBySlug(slug) : companyRepository.existsBySlugAndIdNot(slug, selfId);
	}

	private RecruiterProfile findProfile(Long userId) {
		return recruiterProfileRepository.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Bạn chưa thuộc công ty nào"));
	}

	private Company findCompany(Long companyId) {
		return companyRepository.findById(companyId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
	}

	private static ApiException taxCodeTaken() {
		return new ApiException(HttpStatus.CONFLICT, "TAX_CODE_ALREADY_EXISTS",
				"Mã số thuế đã được một công ty khác đăng ký");
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
