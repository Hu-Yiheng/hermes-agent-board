package com.hermes.board.run.web;

public record RunSummaryResponse(
  Long id,
  String title,
  String status,
  String blockerReason
) {
}
