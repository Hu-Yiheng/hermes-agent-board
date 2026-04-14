package com.hermes.board.run.web;

import java.util.List;

public record RunListResponse(
  List<RunSummaryResponse> items,
  long totalElements,
  int page,
  int size
) {
}
