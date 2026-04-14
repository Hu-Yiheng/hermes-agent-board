package com.hermes.board.auth.service;

import com.hermes.board.auth.config.AuthProperties;
import com.hermes.board.auth.domain.AuthSession;
import com.hermes.board.auth.domain.UserAccount;
import com.hermes.board.auth.repository.AuthSessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
public class RefreshSessionService {

  private final AuthSessionRepository authSessionRepository;
  private final AuthProperties authProperties;
  private final Clock clock;
  private final SecureRandom secureRandom = new SecureRandom();

  public RefreshSessionService(AuthSessionRepository authSessionRepository, AuthProperties authProperties, Clock clock) {
    this.authSessionRepository = authSessionRepository;
    this.authProperties = authProperties;
    this.clock = clock;
  }

  @Transactional
  public RefreshSession createSession(UserAccount user, HttpServletRequest request) {
    String rawToken = generateToken();
    LocalDateTime now = LocalDateTime.now(clock);

    AuthSession session = new AuthSession();
    session.setUser(user);
    session.setRefreshTokenHash(hash(rawToken));
    session.setCreatedAt(now);
    session.setLastUsedAt(now);
    session.setExpiresAt(now.plusDays(authProperties.refreshTokenTtlDays()));
    session.setIp(request.getRemoteAddr());
    session.setUserAgent(request.getHeader("User-Agent"));

    AuthSession saved = authSessionRepository.save(session);
    return new RefreshSession(saved, rawToken);
  }

  @Transactional
  public RefreshSession rotate(String refreshToken, HttpServletRequest request) {
    AuthSession session = authSessionRepository.findByRefreshTokenHash(hash(refreshToken))
      .filter(value -> value.isActive(LocalDateTime.now(clock)))
      .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid refresh token"));

    String newRawToken = generateToken();
    LocalDateTime now = LocalDateTime.now(clock);
    session.setRefreshTokenHash(hash(newRawToken));
    session.setLastUsedAt(now);
    session.setExpiresAt(now.plusDays(authProperties.refreshTokenTtlDays()));
    session.setIp(request.getRemoteAddr());
    session.setUserAgent(request.getHeader("User-Agent"));

    return new RefreshSession(session, newRawToken);
  }

  @Transactional
  public void revoke(String refreshToken) {
    authSessionRepository.findByRefreshTokenHash(hash(refreshToken))
      .ifPresent(session -> session.setRevokedAt(LocalDateTime.now(clock)));
  }

  @Transactional(readOnly = true)
  public UserPrincipal getPrincipal(String refreshToken) {
    AuthSession session = authSessionRepository.findByRefreshTokenHash(hash(refreshToken))
      .filter(value -> value.isActive(LocalDateTime.now(clock)))
      .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid refresh token"));

    UserAccount user = session.getUser();
    return new UserPrincipal(user.getId(), user.getUsername(), user.getRole());
  }

  private String generateToken() {
    byte[] bytes = new byte[32];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private String hash(String rawToken) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 unavailable", exception);
    }
  }

  public record RefreshSession(AuthSession session, String rawToken) {
    public LocalDateTime expiresAt() {
      return session.getExpiresAt();
    }
  }
}
