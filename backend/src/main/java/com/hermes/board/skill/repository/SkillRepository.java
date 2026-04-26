package com.hermes.board.skill.repository;

import com.hermes.board.skill.domain.Skill;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepository extends JpaRepository<Skill, Long> {

  Optional<Skill> findByProfileIdAndExternalSkillId(Long profileId, String externalSkillId);

  List<Skill> findAllByOrderByUseCount30dDesc();

  List<Skill> findAllByProfileIdOrderByUseCount30dDesc(Long profileId);
}
