package com.hermes.board.node.web;

import java.time.LocalDateTime;
import java.util.List;

public record NodeResponse(
  Long id,
  String name,
  String description,
  String baseUrl,
  boolean enabled,
  String status,
  String lastError,
  LocalDateTime lastPingAt,
  LocalDateTime lastSyncedAt,
  String connectorType,
  String connectorConfig,
  String maskedAccessToken,
  List<NodeProfileResponse> profiles
) {
}
