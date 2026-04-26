package com.hermes.board.memory.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MemoryEntryResponse(
  Long id,
  Long profileId,
  String profileName,
  String content,
  String status,
  String source,
  Integer hitCount30d,
  BigDecimal usefulnessScore,
  LocalDateTime lastHitAt,
  boolean pinned,
  boolean stale,
  LocalDateTime updatedAt
) {
}
