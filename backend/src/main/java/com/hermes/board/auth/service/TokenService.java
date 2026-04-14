package com.hermes.board.auth.service;

import com.hermes.board.auth.config.AuthProperties;
import com.hermes.board.auth.domain.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

  private final AuthProperties authProperties;
  private final Clock clock;
  private final SecretKey secretKey;

  public TokenService(AuthProperties authProperties, Clock clock) {
    this.authProperties = authProperties;
    this.clock = clock;
    this.secretKey = Keys.hmacShaKeyFor(sha256(authProperties.jwtSecret()));
  }

  public AccessToken issueAccessToken(UserPrincipal principal) {
    Instant issuedAt = clock.instant();
    Instant expiresAt = issuedAt.plusSeconds(authProperties.accessTokenTtlSeconds());

    String token = Jwts.builder()
      .issuer(authProperties.issuer())
      .subject(String.valueOf(principal.id()))
      .issuedAt(Date.from(issuedAt))
      .expiration(Date.from(expiresAt))
      .claim("username", principal.username())
      .claim("role", principal.role().name())
      .signWith(secretKey)
      .compact();

    return new AccessToken(token, expiresAt);
  }

  public UserPrincipal parseAccessToken(String token) {
    try {
      Claims claims = Jwts.parser()
        .verifyWith(secretKey)
        .build()
        .parseSignedClaims(token)
        .getPayload();

      return new UserPrincipal(
        Long.parseLong(claims.getSubject()),
        claims.get("username", String.class),
        Role.valueOf(claims.get("role", String.class))
      );
    } catch (JwtException | IllegalArgumentException exception) {
      throw new InvalidTokenException("Invalid access token", exception);
    }
  }

  private byte[] sha256(String value) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }

  public record AccessToken(String value, Instant expiresAt) {
  }

  public static class InvalidTokenException extends RuntimeException {
    public InvalidTokenException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
