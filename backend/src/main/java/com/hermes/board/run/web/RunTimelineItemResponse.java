package com.hermes.board.run.web;

import java.time.LocalDateTime;

public record RunTimelineItemResponse(
  LocalDateTime timestamp,
  String category,
  String message
) {
}
