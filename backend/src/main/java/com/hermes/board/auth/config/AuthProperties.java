package com.hermes.board.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
  String issuer,
  long accessTokenTtlSeconds,
  long refreshTokenTtlDays,
  String refreshCookieName,
  String jwtSecret,
  String encryptionSecret
) {
  public AuthProperties {
    issuer = issuer == null || issuer.isBlank() ? "hermes-agent-board" : issuer;
    accessTokenTtlSeconds = accessTokenTtlSeconds <= 0 ? 900 : accessTokenTtlSeconds;
    refreshTokenTtlDays = refreshTokenTtlDays <= 0 ? 7 : refreshTokenTtlDays;
    refreshCookieName = refreshCookieName == null || refreshCookieName.isBlank() ? "hermes_refresh_token" : refreshCookieName;
    jwtSecret = jwtSecret == null || jwtSecret.isBlank() ? "hermes-agent-board-dev-secret" : jwtSecret;
    encryptionSecret = encryptionSecret == null || encryptionSecret.isBlank()
      ? "hermes-agent-board-encryption-key"
      : encryptionSecret;
  }
}
