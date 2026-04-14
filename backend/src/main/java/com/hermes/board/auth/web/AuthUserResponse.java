package com.hermes.board.auth.web;

public record AuthUserResponse(
  String username,
  String role,
  String token
) {
}
