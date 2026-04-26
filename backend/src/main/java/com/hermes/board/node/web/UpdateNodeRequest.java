package com.hermes.board.node.web;

import com.hermes.board.node.domain.NodeConnectorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateNodeRequest(
  @NotBlank String name,
  String description,
  @NotBlank String baseUrl,
  String accessToken,
  @NotNull Boolean enabled,
  NodeConnectorType connectorType,
  String connectorConfig
) {
}
