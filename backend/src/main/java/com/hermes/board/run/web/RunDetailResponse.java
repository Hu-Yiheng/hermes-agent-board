package com.hermes.board.run.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RunDetailResponse(
  Long id,
  String externalRunId,
  String title,
  String status,
  String blockerReason,
  String sourceNode,
  String profileName,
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
  String parentExternalRunId,
  Long parentRunId,
  LocalDateTime startedAt,
  LocalDateTime finishedAt,
  LocalDateTime syncedAt,
  List<RunTimelineItemResponse> timeline,
  List<RunLogItemResponse> logs,
  List<RunCheckpointResponse> checkpoints,
  List<RunChildResponse> childRuns
) {
}
