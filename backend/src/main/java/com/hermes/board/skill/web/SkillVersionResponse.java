package com.hermes.board.skill.web;

import java.time.LocalDateTime;

public record SkillVersionResponse(
  int version,
  LocalDateTime updatedAt,
  String summary
) {
}
