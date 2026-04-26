package com.hermes.board.memory.web;

public record UpdateMemoryEntryRequest(
  String content,
  String status,
  Boolean pinned
) {
}
