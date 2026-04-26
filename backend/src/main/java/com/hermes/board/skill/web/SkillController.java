package com.hermes.board.skill.web;

import com.hermes.board.skill.domain.Skill;
import com.hermes.board.skill.repository.SkillRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/skills")
public class SkillController {

  private final SkillRepository skillRepository;

  public SkillController(SkillRepository skillRepository) {
    this.skillRepository = skillRepository;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<SkillResponse> listSkills(@RequestParam(required = false) Long profileId) {
    List<Skill> skills = profileId == null
      ? skillRepository.findAllByOrderByUseCount30dDesc()
      : skillRepository.findAllByProfileIdOrderByUseCount30dDesc(profileId);
    return skills.stream().map(this::toResponse).toList();
  }

  @PostMapping("/{skillId}/toggle")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
  @Transactional
  public SkillResponse toggleEnabled(@PathVariable Long skillId) {
    Skill skill = skillRepository.findById(skillId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Skill not found"));
    skill.setEnabled(!skill.isEnabled());
    skill.setUpdatedAt(LocalDateTime.now());
    return toResponse(skillRepository.save(skill));
  }

  @GetMapping("/{skillId}/versions")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  @Transactional(readOnly = true)
  public List<SkillVersionResponse> listVersions(@PathVariable Long skillId) {
    Skill skill = skillRepository.findById(skillId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Skill not found"));
    return List.of(new SkillVersionResponse(skill.getVersion(), skill.getUpdatedAt(), skill.getDescription()));
  }

  private SkillResponse toResponse(Skill skill) {
    return new SkillResponse(
      skill.getId(),
      skill.getProfile() != null ? skill.getProfile().getId() : null,
      skill.getProfile() != null ? skill.getProfile().getDisplayName() : null,
      skill.getExternalSkillId(),
      skill.getName(),
      skill.getCategory(),
      skill.getDescription(),
      skill.getSourceType(),
      skill.isEnabled(),
      skill.getVersion(),
      skill.getUseCount7d(),
      skill.getUseCount30d(),
      skill.getSuccessRate30d(),
      skill.getAvgDurationSavedSec(),
      skill.getAvgCostSavedUsd(),
      skill.getLastUsedAt(),
      skill.getUpdatedAt()
    );
  }
}
