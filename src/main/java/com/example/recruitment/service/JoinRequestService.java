package com.example.recruitment.service;

import com.example.recruitment.dto.recruiter.CompanySummaryResponse;
import com.example.recruitment.dto.recruiter.CreateJoinRequestRequest;
import com.example.recruitment.dto.recruiter.JoinRequestResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyJoinRequest;
import com.example.recruitment.entity.User;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JoinRequestStatus;
import com.example.recruitment.entity.enums.MembershipRole;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyJoinRequestRepository;
import com.example.recruitment.repository.CompanyRepository;
import com.example.recruitment.repository.RecruiterProfileRepository;
import com.example.recruitment.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Recruiter side of company join requests (UC-11). A recruiter who belongs to no company searches a VERIFIED
 * company, sends a request, and may cancel it while it is pending. Approval is handled by
 * {@link CompanyJoinRequestService}.
 */
@Service
@RequiredArgsConstructor
public class JoinRequestService {

	static final int MIN_QUERY_LENGTH = 2;
	static final int DEFAULT_LIMIT = 20;
	static final int MAX_LIMIT = 50;

	private final CompanyRepository companyRepository;
	private final RecruiterProfileRepository recruiterProfileRepository;
	private final CompanyJoinRequestRepository joinRequestRepository;
	private final UserRepository userRepository;
	private final EmailSender emailSender;

	/** Searches VERIFIED companies by name or by exact tax code. */
	@Transactional(readOnly = true)
	public List<CompanySummaryResponse> searchCompanies(String q, Integer limit) {
		String text = trimToNull(q);
		if (text == null || text.length() < MIN_QUERY_LENGTH) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SEARCH_QUERY",
					"Vui lòng nhập ít nhất 2 ký tự để tìm công ty");
		}
		int size = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
		Pageable pageable = PageRequest.of(0, size, Sort.by("name", "id"));
		return companyRepository.searchVerified(CompanyStatus.VERIFIED, AdminCompanyService.toLikePattern(text), text,
						pageable)
				.stream()
				.map(CompanySummaryResponse::from)
				.toList();
	}

	/** Sends a request to join a company. Only one pending request per user is allowed. */
	@Transactional
	public JoinRequestResponse create(Long userId, CreateJoinRequestRequest request) {
		if (recruiterProfileRepository.existsById(userId)) {
			throw new ApiException(HttpStatus.CONFLICT, "ALREADY_IN_COMPANY",
					"Bạn đã thuộc một công ty nên không thể gửi yêu cầu gia nhập");
		}
		Company company = findCompany(request.companyId());
		if (company.getStatus() != CompanyStatus.VERIFIED) {
			throw new ApiException(HttpStatus.CONFLICT, "COMPANY_NOT_ACCEPTING_REQUESTS",
					"Công ty chưa được duyệt hoặc đang tạm ngưng nên chưa nhận yêu cầu gia nhập");
		}
		if (joinRequestRepository.existsByUserIdAndStatus(userId, JoinRequestStatus.PENDING)) {
			throw new ApiException(HttpStatus.CONFLICT, "JOIN_REQUEST_ALREADY_PENDING",
					"Bạn đang có một yêu cầu gia nhập chờ duyệt. Hãy huỷ yêu cầu đó trước khi gửi yêu cầu mới");
		}

		CompanyJoinRequest saved = joinRequestRepository.save(new CompanyJoinRequest(company.getId(), userId,
				request.fullName().trim(), trimToNull(request.jobTitle()), trimToNull(request.phone()),
				trimToNull(request.message())));
		notifyManagers(company, saved);
		return JoinRequestResponse.from(saved, company);
	}

	/** The recruiter's own requests, newest first. */
	@Transactional(readOnly = true)
	public List<JoinRequestResponse> listMine(Long userId) {
		List<CompanyJoinRequest> requests = joinRequestRepository.findByUserIdOrderByCreatedAtDesc(userId);
		Set<Long> companyIds = requests.stream().map(CompanyJoinRequest::getCompanyId).collect(Collectors.toSet());
		Map<Long, Company> companies = companyRepository.findAllById(companyIds).stream()
				.collect(Collectors.toMap(Company::getId, Function.identity()));
		return requests.stream()
				.map(request -> JoinRequestResponse.from(request, companies.get(request.getCompanyId())))
				.toList();
	}

	/** Cancels the recruiter's own request while it is still pending. */
	@Transactional
	public JoinRequestResponse cancel(Long userId, Long requestId) {
		CompanyJoinRequest request = joinRequestRepository.findByIdAndUserId(requestId, userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "JOIN_REQUEST_NOT_FOUND",
						"Không tìm thấy yêu cầu gia nhập"));
		if (request.getStatus() != JoinRequestStatus.PENDING) {
			throw notPending();
		}
		int updated = joinRequestRepository.updateStatusIfCurrent(requestId, JoinRequestStatus.PENDING,
				JoinRequestStatus.CANCELLED, null, null, LocalDateTime.now());
		if (updated == 0) {
			throw notPending();
		}
		// The bulk update cleared the persistence context, so load the request again.
		CompanyJoinRequest cancelled = joinRequestRepository.findById(requestId)
				.orElseThrow(() -> new IllegalStateException("Join request " + requestId + " disappeared"));
		return JoinRequestResponse.from(cancelled, findCompany(cancelled.getCompanyId()));
	}

	/** Emails the owner and admins of the company that a new request has arrived, except those who turned off emails. */
	private void notifyManagers(Company company, CompanyJoinRequest request) {
		String requesterEmail = userRepository.findById(request.getUserId()).map(User::getEmail).orElse("");
		String subject = "Có yêu cầu gia nhập công ty " + company.getName();
		String body = "Xin chào,\n\n" + request.getFullName() + " (" + requesterEmail
				+ ") vừa gửi yêu cầu gia nhập công ty " + company.getName() + ".\n\n"
				+ "Vui lòng vào mục duyệt yêu cầu gia nhập để xem và xử lý.\n\n"
				+ "Trân trọng,\nHệ thống tuyển dụng";
		for (String recipient : recruiterProfileRepository.findNotifiableMemberEmails(company.getId(),
				List.of(MembershipRole.OWNER, MembershipRole.ADMIN))) {
			emailSender.send(recipient, subject, body);
		}
	}

	private Company findCompany(Long companyId) {
		return companyRepository.findById(companyId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "COMPANY_NOT_FOUND",
						"Không tìm thấy công ty"));
	}

	private static ApiException notPending() {
		return new ApiException(HttpStatus.CONFLICT, "JOIN_REQUEST_NOT_PENDING",
				"Yêu cầu gia nhập này không còn ở trạng thái chờ duyệt");
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
