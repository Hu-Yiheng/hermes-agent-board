package com.hermes.board.run.web;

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
  LocalDateTime syncedAt,
  List<RunTimelineItemResponse> timeline,
  List<RunLogItemResponse> logs,
  List<RunCheckpointResponse> checkpoints
) {
}
