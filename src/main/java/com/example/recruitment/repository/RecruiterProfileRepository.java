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

	/**
	 * Emails of the members of a company who have one of the given roles, leaving out those who turned off email
	 * notifications (UC-14). A member without a notification_preferences row receives emails.
	 */
	@Query("""
			SELECT u.email FROM RecruiterProfile p, User u
			WHERE u.id = p.userId AND p.companyId = :companyId AND p.membershipRole IN :roles
			  AND NOT EXISTS (SELECT n FROM NotificationPreference n WHERE n.userId = u.id AND n.emailEnabled = false)
			""")
	List<String> findNotifiableMemberEmails(@Param("companyId") Long companyId, @Param("roles") Collection<MembershipRole> roles);
}
