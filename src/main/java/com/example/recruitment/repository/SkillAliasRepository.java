package com.example.recruitment.repository;

import com.example.recruitment.entity.SkillAlias;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SkillAliasRepository extends JpaRepository<SkillAlias, Long> {

	boolean existsByAlias(String alias);

	List<SkillAlias> findBySkillIdInOrderByIdAsc(Collection<Long> skillIds);

	Optional<SkillAlias> findByIdAndSkillId(Long id, Long skillId);
}
