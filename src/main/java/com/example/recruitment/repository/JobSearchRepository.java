package com.example.recruitment.repository;

import com.example.recruitment.entity.Job;
import com.example.recruitment.entity.enums.CompanyStatus;
import com.example.recruitment.entity.enums.JobStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Job searches whose filters are all optional. The JPQL is assembled from the filters that are set, which keeps each
 * query simple for the database (a single "{@code :param IS NULL OR ...}" query cannot use indexes well) and uses
 * only plain JPA, so it does not depend on the Specification API of a given Spring Data release.
 */
@Repository
public class JobSearchRepository {

	@PersistenceContext
	private EntityManager entityManager;

	/**
	 * Jobs anyone may see (UC-27): PUBLISHED, not expired, of a VERIFIED company, newest publication first.
	 */
	public Page<Job> searchPublic(JobSearchFilter filter, LocalDateTime now, Pageable pageable) {
		return searchPublic(filter, now, null, pageable);
	}

	/**
	 * The same search. When {@code publishedAfter} is set, only jobs published after that moment are returned (job
	 * alerts, decision P9-12).
	 */
	public Page<Job> searchPublic(JobSearchFilter filter, LocalDateTime now, LocalDateTime publishedAfter,
								  Pageable pageable) {
		return publicQuery(filter, now, publishedAfter).page("j.publishedAt DESC, j.id DESC", pageable);
	}

	/**
	 * The same search, highest salary first ({@code salaryMax}, else {@code salaryMin}), jobs without salary last.
	 * Amounts of different currencies cannot be compared, so only jobs in the filter's currency are returned.
	 */
	public Page<Job> searchPublicBySalary(JobSearchFilter filter, LocalDateTime now, Pageable pageable) {
		Query query = publicQuery(filter, now, null);
		if (filter.salaryMin() == null) {
			query.where("j.salaryCurrency = :currency", "currency", filter.salaryCurrency());
		}
		return query.page("CASE WHEN COALESCE(j.salaryMax, j.salaryMin) IS NULL THEN 1 ELSE 0 END, "
				+ "COALESCE(j.salaryMax, j.salaryMin) DESC, j.publishedAt DESC, j.id DESC", pageable);
	}

	/** The conditions every public search shares. */
	private Query publicQuery(JobSearchFilter filter, LocalDateTime now, LocalDateTime publishedAfter) {
		Query query = new Query()
				.where("j.status = :published", "published", JobStatus.PUBLISHED)
				.where("j.expiresAt > :now", "now", now)
				.where("EXISTS (SELECT c.id FROM Company c WHERE c.id = j.companyId AND c.status = :verified)",
						"verified", CompanyStatus.VERIFIED);
		if (publishedAfter != null) {
			query.where("j.publishedAt > :publishedAfter", "publishedAfter", publishedAfter);
		}
		List<String> keywords = filter.keywordPatterns() == null ? List.of() : filter.keywordPatterns();
		for (int i = 0; i < keywords.size(); i++) {
			query.where("j.searchText LIKE :keyword" + i + " ESCAPE '!'", "keyword" + i, keywords.get(i));
		}
		if (filter.locationPattern() != null) {
			query.where("j.locationSearch LIKE :location ESCAPE '!'", "location", filter.locationPattern());
		}
		if (filter.employmentType() != null) {
			query.where("j.employmentType = :employmentType", "employmentType", filter.employmentType());
		}
		if (filter.workplaceType() != null) {
			query.where("j.workplaceType = :workplaceType", "workplaceType", filter.workplaceType());
		}
		if (filter.experienceLevel() != null) {
			query.where("j.experienceLevel = :experienceLevel", "experienceLevel", filter.experienceLevel());
		}
		if (filter.salaryMin() != null) {
			query.where("j.salaryCurrency = :currency", "currency", filter.salaryCurrency())
					.where("COALESCE(j.salaryMax, j.salaryMin) >= :salaryMin", "salaryMin", filter.salaryMin());
		}
		if (filter.categoryIds() != null && !filter.categoryIds().isEmpty()) {
			query.where("j.categoryId IN :categoryIds", "categoryIds", filter.categoryIds());
		}
		if (filter.skillIds() != null && !filter.skillIds().isEmpty()) {
			query.where("EXISTS (SELECT js.skillId FROM JobSkill js WHERE js.jobId = j.id AND js.skillId IN :skillIds)",
					"skillIds", filter.skillIds());
		}
		return query;
	}

	/**
	 * Jobs of a company for its recruiters (UC-23), last changed first.
	 *
	 * @param createdBy only the jobs of this recruiter, or null for every job of the company
	 * @param status    the status users see (an expired PUBLISHED job counts as EXPIRED), or null for all
	 */
	public Page<Job> findForRecruiter(Long companyId, Long createdBy, JobStatus status, LocalDateTime now,
									  Pageable pageable) {
		Query query = new Query().where("j.companyId = :companyId", "companyId", companyId);
		if (createdBy != null) {
			query.where("j.createdBy = :createdBy", "createdBy", createdBy);
		}
		if (status == JobStatus.PUBLISHED) {
			query.where("j.status = :published", "published", JobStatus.PUBLISHED)
					.where("(j.expiresAt IS NULL OR j.expiresAt > :now)", "now", now);
		} else if (status == JobStatus.EXPIRED) {
			query.where("(j.status = :expired OR (j.status = :published AND j.expiresAt <= :now))",
							"expired", JobStatus.EXPIRED)
					.param("published", JobStatus.PUBLISHED)
					.param("now", now);
		} else if (status != null) {
			query.where("j.status = :status", "status", status);
		}
		return query.page("j.updatedAt DESC, j.id DESC", pageable);
	}

	/** Collects WHERE conditions and their parameters, then runs the page query and the count query. */
	private final class Query {

		private final StringBuilder where = new StringBuilder();
		private final Map<String, Object> params = new LinkedHashMap<>();

		Query where(String condition, String name, Object value) {
			where.append(where.isEmpty() ? " WHERE " : " AND ").append(condition);
			return param(name, value);
		}

		Query param(String name, Object value) {
			params.put(name, value);
			return this;
		}

		Page<Job> page(String orderBy, Pageable pageable) {
			TypedQuery<Job> select = entityManager.createQuery("SELECT j FROM Job j" + where + " ORDER BY " + orderBy,
					Job.class);
			TypedQuery<Long> count = entityManager.createQuery("SELECT COUNT(j) FROM Job j" + where, Long.class);
			params.forEach((name, value) -> {
				select.setParameter(name, value);
				count.setParameter(name, value);
			});
			select.setFirstResult((int) pageable.getOffset());
			select.setMaxResults(pageable.getPageSize());
			return new PageImpl<>(select.getResultList(), pageable, count.getSingleResult());
		}
	}
}
