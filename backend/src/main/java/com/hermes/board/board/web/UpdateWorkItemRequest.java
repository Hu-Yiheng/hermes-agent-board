package com.hermes.board.board.web;

public record UpdateWorkItemRequest(
  String status,
  String owner,
  String priority
) {
}
