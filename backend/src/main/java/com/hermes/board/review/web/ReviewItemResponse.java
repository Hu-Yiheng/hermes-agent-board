package com.hermes.board.review.web;

import java.time.LocalDateTime;

public record ReviewItemResponse(
  Long id,
  String reviewType,
  String status,
  String title,
  String summary,
  Long linkedRunId,
  Long linkedMemoryId,
  LocalDateTime createdAt,
  LocalDateTime resolvedAt
) {
}
