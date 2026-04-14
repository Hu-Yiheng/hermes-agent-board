package com.hermes.board.auth.web;

public record AuthUserResponse(
  String accessToken,
  String expiresAt,
  AuthUserView user
) {
}
