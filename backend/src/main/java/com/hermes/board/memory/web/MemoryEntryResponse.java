package com.hermes.board.memory.web;

import java.time.LocalDateTime;

public record MemoryEntryResponse(
  Long id,
  Long profileId,
  String profileName,
  String content,
  String status,
  String source,
  LocalDateTime updatedAt
) {
}
