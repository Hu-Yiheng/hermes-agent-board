package com.hermes.board.run.web;

public record PromoteRunRequest(
  String name,
  String schedule,
  String prompt,
  String deliver
) {
}
