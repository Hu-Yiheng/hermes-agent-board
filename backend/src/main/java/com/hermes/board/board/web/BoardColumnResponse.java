package com.hermes.board.board.web;

import java.util.List;

public record BoardColumnResponse(
  String key,
  String title,
  List<WorkItemResponse> items
) {
}
