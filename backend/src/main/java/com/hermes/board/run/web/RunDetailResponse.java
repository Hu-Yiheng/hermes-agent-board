package com.hermes.board.run.web;

import java.util.List;

public record RunDetailResponse(
  Long id,
  String title,
  String status,
  List<String> timeline
) {
}
