package com.hermes.board.board.web;

public record WorkItemResponse(
  Long id,
  String itemType,
  String title,
  String status,
  String priority,
  String owner,
  String nodeName,
  String profileName,
  String recommendedAction,
  Long linkedRunId,
  Long linkedReviewId
) {
}
