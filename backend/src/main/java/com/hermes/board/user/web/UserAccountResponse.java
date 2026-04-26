package com.hermes.board.user.web;

public record UserAccountResponse(
  Long id,
  String username,
  String role
) {
}
