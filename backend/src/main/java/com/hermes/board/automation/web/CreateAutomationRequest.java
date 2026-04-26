package com.hermes.board.automation.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateAutomationRequest(
  @NotNull Long profileId,
  @NotBlank String name,
  @NotBlank String schedule,
  String prompt,
  String deliver
) {
}
