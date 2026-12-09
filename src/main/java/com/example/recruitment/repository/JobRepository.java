package com.example.recruitment.repository;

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

	/** Writes {@code to} on every job still in {@code from} whose {@code expiresAt} has passed. Returns the row count. */
	@Modifying
	@Query("""
			UPDATE Job j SET j.status = :to, j.updatedAt = :now
			WHERE j.status = :from AND j.expiresAt <= :now
			""")
	int expire(@Param("from") JobStatus from, @Param("to") JobStatus to, @Param("now") LocalDateTime now);
}
