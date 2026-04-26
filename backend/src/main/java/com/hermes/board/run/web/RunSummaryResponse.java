package com.hermes.board.run.web;

import java.math.BigDecimal;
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
  String sourcePlatform,
  String model,
  String provider,
  Long durationMs,
  Integer toolCallCount,
  Integer childRunCount,
  BigDecimal estimatedCostUsd,
  String failureStage,
  String rootCauseCategory,
  boolean hasCheckpoint,
  boolean needsReview,
  LocalDateTime startedAt,
  LocalDateTime finishedAt,
  LocalDateTime updatedAt
) {
}
