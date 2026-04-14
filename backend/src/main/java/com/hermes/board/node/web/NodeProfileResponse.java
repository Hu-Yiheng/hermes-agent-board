package com.hermes.board.node.web;

public record NodeProfileResponse(
  Long id,
  String profileKey,
  String displayName,
  String status
) {
}
