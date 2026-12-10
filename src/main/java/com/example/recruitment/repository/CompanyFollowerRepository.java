package com.example.recruitment.repository;

import com.example.recruitment.entity.CompanyFollower;
import com.example.recruitment.entity.CompanyFollowerId;
import com.example.recruitment.entity.enums.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** Companies followed by candidates (UC-39). */
public interface CompanyFollowerRepository extends JpaRepository<CompanyFollower, CompanyFollowerId> {

	boolean existsByCandidateIdAndCompanyId(Long candidateId, Long companyId);

	/** Removes the follow and returns how many rows were removed (0 when it was not followed). */
	long deleteByCandidateIdAndCompanyId(Long candidateId, Long companyId);

	Page<CompanyFollower> findByCandidateId(Long candidateId, Pageable pageable);

	/** Open jobs (given status, not past {@code expiresAt}) per company. Companies without open jobs are left out. */
	@Query("""
			SELECT j.companyId AS companyId, COUNT(j) AS openCount FROM Job j
			WHERE j.companyId IN :companyIds AND j.status = :status AND j.expiresAt > :now
			GROUP BY j.companyId
			""")
	List<OpenJobCount> countOpenJobs(@Param("companyIds") Collection<Long> companyIds,
									 @Param("status") JobStatus status, @Param("now") LocalDateTime now);

	/** The candidates following a company, for the new-job notice (decision P9-5). */
	@Query("SELECT f.candidateId FROM CompanyFollower f WHERE f.companyId = :companyId")
	List<Long> findCandidateIdsByCompanyId(@Param("companyId") Long companyId);

	/** One row of {@link #countOpenJobs}. */
	interface OpenJobCount {

		Long getCompanyId();

		Long getOpenCount();
	}
}
