package com.hermes.board.automation.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AutomationResponse(
  Long id,
  Long profileId,
  String profileName,
  String externalJobId,
  String name,
  String schedule,
  String state,
  String prompt,
  String deliver,
  LocalDateTime lastRunAt,
  LocalDateTime nextRunAt,
  BigDecimal successRate30d,
  Long avgDurationMs,
  BigDecimal avgCostUsd,
  Integer selfContainedScore,
  Integer deliveryHealth,
  Integer overlapRisk,
  LocalDateTime updatedAt
) {
}
