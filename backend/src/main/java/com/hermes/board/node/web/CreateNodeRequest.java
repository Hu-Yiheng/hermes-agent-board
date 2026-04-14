package com.hermes.board.node.web;

import jakarta.validation.constraints.NotBlank;

public record CreateNodeRequest(
  @NotBlank String name,
  @NotBlank String baseUrl,
  @NotBlank String accessToken
) {
}
