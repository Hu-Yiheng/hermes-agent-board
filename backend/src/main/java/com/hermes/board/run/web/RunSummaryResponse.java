package com.hermes.board.run.web;

import java.time.LocalDateTime;

public record RunSummaryResponse(
  Long id,
  String externalRunId,
  Long nodeId,
  String nodeName,
  Long profileId,
  String profileName,
  String title,
  String status,
  String blockerReason,
  LocalDateTime startedAt,
  LocalDateTime finishedAt,
  LocalDateTime updatedAt
) {
}
