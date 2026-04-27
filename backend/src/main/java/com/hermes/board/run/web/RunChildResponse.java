package com.hermes.board.run.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RunChildResponse(
  Long id,
  String externalRunId,
  String title,
  String status,
  String model,
  Long durationMs,
  BigDecimal estimatedCostUsd,
  LocalDateTime startedAt
) {
}
