package com.example.recruitment.repository;

import com.example.recruitment.entity.RecruiterProfile;
import com.example.recruitment.entity.enums.MembershipRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

/** Recruiter profiles keyed by user id; {@code findById} and {@code existsById} take the user id. */
public interface RecruiterProfileRepository extends JpaRepository<RecruiterProfile, Long> {

	List<RecruiterProfile> findByCompanyIdIn(Collection<Long> companyIds);

	/** Emails of the members of a company who have one of the given roles. */
	@Query("""
			SELECT u.email FROM RecruiterProfile p, User u
			WHERE u.id = p.userId AND p.companyId = :companyId AND p.membershipRole IN :roles
			""")
	List<String> findMemberEmails(@Param("companyId") Long companyId, @Param("roles") Collection<MembershipRole> roles);
}
