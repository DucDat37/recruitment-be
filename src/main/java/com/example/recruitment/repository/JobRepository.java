package com.example.recruitment.repository;

import org.springframework.data.domain.Pageable;
import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Job postings. Searches with optional filters are in {@link JobSearchRepository}. */
public interface JobRepository extends JpaRepository<Job, Long> {

	/** Loads the job and locks its row until the transaction ends, so changes to one job run one after another. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT j FROM Job j WHERE j.id = :id")
	Optional<Job> findByIdForUpdate(@Param("id") Long id);

	/** A job anyone may see: {@code status} PUBLISHED, not past {@code expiresAt}, of a company with {@code companyStatus}. */
	@Query("""
			SELECT j FROM Job j
			WHERE j.id = :id AND j.status = :status AND j.expiresAt > :now
			  AND EXISTS (SELECT c.id FROM Company c WHERE c.id = j.companyId AND c.status = :companyStatus)
			""")
	Optional<Job> findVisible(@Param("id") Long id, @Param("status") JobStatus status,
							  @Param("now") LocalDateTime now, @Param("companyStatus") CompanyStatus companyStatus);

	/** The ids among {@code ids} that anyone may see, with the same rule as {@link #findVisible}. Used to check a batch. */
	@Query("""
			SELECT j.id FROM Job j
			WHERE j.id IN :ids AND j.status = :status AND j.expiresAt > :now
			  AND EXISTS (SELECT c.id FROM Company c WHERE c.id = j.companyId AND c.status = :companyStatus)
			""")
	List<Long> findVisibleIds(@Param("ids") Collection<Long> ids, @Param("status") JobStatus status,
							  @Param("now") LocalDateTime now, @Param("companyStatus") CompanyStatus companyStatus);

	List<Job> findByCompanyId(Long companyId);

	/** Rewrites the search columns only: {@code updatedAt} is kept, since the posting itself did not change. */
	@Modifying(flushAutomatically = true)
	@Query("""
			UPDATE Job j SET j.searchText = :searchText, j.locationSearch = :locationSearch, j.updatedAt = j.updatedAt
			WHERE j.id = :id
			""")
	void updateSearchColumns(@Param("id") Long id, @Param("searchText") String searchText,
							 @Param("locationSearch") String locationSearch);

	/** Writes {@code to} on every job still in {@code from} whose {@code expiresAt} has passed. Returns the row count. */
	@Modifying
	@Query("""
			UPDATE Job j SET j.status = :to, j.updatedAt = :now
			WHERE j.status = :from AND j.expiresAt <= :now
			""")
	int expire(@Param("from") JobStatus from, @Param("to") JobStatus to, @Param("now") LocalDateTime now);

	/**
	 * A job candidates can see: published, not expired, and from a verified company (plan P11-9). Used by the public
	 * statistics and by the open-job counts.
	 */
	String OPEN_JOB = "j.status = com.example.recruitment.entity.enums.JobStatus.PUBLISHED AND j.expiresAt > :now "
			+ "AND j.companyId IN (SELECT c.id FROM Company c "
			+ "WHERE c.status = com.example.recruitment.entity.enums.CompanyStatus.VERIFIED)";

	/** Jobs per status, for the admin dashboard (UC-52). */
	@Query("SELECT j.status, COUNT(j) FROM Job j GROUP BY j.status")
	List<Object[]> countByStatus();

	/** Jobs per status of one recruiter's own postings (UC-52). */
	@Query("SELECT j.status, COUNT(j) FROM Job j WHERE j.createdBy = :userId GROUP BY j.status")
	List<Object[]> countByStatusForCreator(@Param("userId") Long userId);

	/** The newest postings of one recruiter, for the recruiter dashboard. */
	List<Job> findTop20ByCreatedByOrderByCreatedAtDesc(Long createdBy);

	@Query("SELECT COUNT(j) FROM Job j WHERE " + OPEN_JOB)
	long countOpen(@Param("now") LocalDateTime now);

	@Query("SELECT COUNT(j) FROM Job j WHERE " + OPEN_JOB + " AND j.publishedAt >= :since")
	long countOpenPublishedSince(@Param("now") LocalDateTime now, @Param("since") LocalDateTime since);

	@Query("SELECT COUNT(DISTINCT j.companyId) FROM Job j WHERE " + OPEN_JOB)
	long countHiringCompanies(@Param("now") LocalDateTime now);

	@Query("SELECT j FROM Job j WHERE " + OPEN_JOB + " ORDER BY j.publishedAt DESC")
	List<Job> findLatestOpen(@Param("now") LocalDateTime now, Pageable pageable);

	/** Rows of (date, count) of jobs published from verified companies since {@code since}. */
	@Query("SELECT FUNCTION('DATE', j.publishedAt), COUNT(j) FROM Job j WHERE j.publishedAt >= :since "
			+ "AND j.companyId IN (SELECT c.id FROM Company c "
			+ "WHERE c.status = com.example.recruitment.entity.enums.CompanyStatus.VERIFIED) "
			+ "GROUP BY FUNCTION('DATE', j.publishedAt) ORDER BY FUNCTION('DATE', j.publishedAt)")
	List<Object[]> countPublishedPerDaySince(@Param("since") LocalDateTime since);

	/**
	 * Open jobs per top-level category. A job in a child category is counted once, under its parent (plan P11-11).
	 * Rows of (category id, category name, job count).
	 */
	@Query(value = "SELECT COALESCE(p.id, c.id), COALESCE(p.name, c.name), COUNT(j.id) "
			+ "FROM jobs j JOIN job_categories c ON c.id = j.category_id "
			+ "LEFT JOIN job_categories p ON p.id = c.parent_id "
			+ "WHERE j.status = 'PUBLISHED' AND j.expires_at > :now "
			+ "AND j.company_id IN (SELECT co.id FROM companies co WHERE co.status = 'VERIFIED') "
			+ "GROUP BY COALESCE(p.id, c.id), COALESCE(p.name, c.name) "
			+ "ORDER BY COUNT(j.id) DESC", nativeQuery = true)
	List<Object[]> countOpenByRootCategory(@Param("now") LocalDateTime now);
}
