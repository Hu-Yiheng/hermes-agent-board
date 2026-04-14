package com.hermes.board.run.web;

import java.time.LocalDateTime;

public record RunLogItemResponse(
  LocalDateTime timestamp,
  String level,
  String message
) {
}
