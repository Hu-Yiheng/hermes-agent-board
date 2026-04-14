package com.hermes.board.run.web;

import java.time.LocalDateTime;

public record RunCheckpointResponse(
  String checkpointId,
  LocalDateTime createdAt,
  String summary
) {
}
