package com.hermes.board.node.web;

import java.time.LocalDateTime;

public record NodeResponse(
  Long id,
  String name,
  String baseUrl,
  String status,
  LocalDateTime lastSyncedAt
) {
}
