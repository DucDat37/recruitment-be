package com.example.recruitment.service;

import com.example.recruitment.dto.interaction.CompanyFollowResponse;
import com.example.recruitment.entity.Company;
import com.example.recruitment.entity.CompanyFollower;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import com.example.recruitment.exception.ApiException;
import com.example.recruitment.repository.CompanyFollowerRepository;
import com.example.recruitment.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyFollowServiceTest {

	private static final Long CANDIDATE_ID = 8L;
	private static final Long COMPANY_ID = 3L;
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 10, 0);

	@Mock
	private CompanyFollowerRepository followerRepository;

	@Mock
	private CompanyRepository companyRepository;

	@Mock
	private Company company;

	private CompanyFollowService service;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(RecruiterJobService.ZONE).toInstant(), RecruiterJobService.ZONE);
		service = new CompanyFollowService(followerRepository, companyRepository, clock);
	}

	@Test
	void follow_rejectsCompanyThatIsNotVerified() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
		when(company.getStatus()).thenReturn(CompanyStatus.PENDING);

		assertThatThrownBy(() -> service.follow(CANDIDATE_ID, COMPANY_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("COMPANY_NOT_FOUND");
				});
		verify(followerRepository, never()).saveAndFlush(any());
	}

	@Test
	void follow_rejectsCompanyAlreadyFollowed() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
		when(company.getStatus()).thenReturn(CompanyStatus.VERIFIED);
		when(followerRepository.existsByCandidateIdAndCompanyId(CANDIDATE_ID, COMPANY_ID)).thenReturn(true);

		assertThatThrownBy(() -> service.follow(CANDIDATE_ID, COMPANY_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(ex.getCode()).isEqualTo("COMPANY_ALREADY_FOLLOWED");
				});
		verify(followerRepository, never()).saveAndFlush(any());
	}

	@Test
	void follow_storesFollowForVerifiedCompany() {
		when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
		when(company.getStatus()).thenReturn(CompanyStatus.VERIFIED);
		when(followerRepository.existsByCandidateIdAndCompanyId(CANDIDATE_ID, COMPANY_ID)).thenReturn(false);
		when(followerRepository.countOpenJobs(anyCollection(), eq(JobStatus.PUBLISHED), eq(NOW)))
				.thenReturn(List.of());

		CompanyFollowResponse response = service.follow(CANDIDATE_ID, COMPANY_ID);

		assertThat(response.available()).isTrue();
		assertThat(response.openJobCount()).isZero();
		assertThat(response.followedAt()).isEqualTo(NOW);
		verify(followerRepository).saveAndFlush(any(CompanyFollower.class));
	}

	@Test
	void unfollow_answersNotFoundWhenNotFollowed() {
		when(followerRepository.deleteByCandidateIdAndCompanyId(CANDIDATE_ID, COMPANY_ID)).thenReturn(0L);

		assertThatThrownBy(() -> service.unfollow(CANDIDATE_ID, COMPANY_ID))
				.isInstanceOfSatisfying(ApiException.class, ex -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getCode()).isEqualTo("COMPANY_FOLLOW_NOT_FOUND");
				});
	}
}
