package com.hermes.board.node.web;

public record NodePingResponse(
  Long nodeId,
  boolean online,
  String message
) {
}
