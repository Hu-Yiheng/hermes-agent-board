package com.hermes.board.skill.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SkillResponse(
  Long id,
  Long profileId,
  String profileName,
  String externalSkillId,
  String name,
  String category,
  String description,
  String sourceType,
  boolean enabled,
  int version,
  int useCount7d,
  int useCount30d,
  BigDecimal successRate30d,
  Integer avgDurationSavedSec,
  BigDecimal avgCostSavedUsd,
  LocalDateTime lastUsedAt,
  LocalDateTime updatedAt
) {
}
