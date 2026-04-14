package com.hermes.board.auth.service;

import com.hermes.board.auth.domain.UserAccount;
import com.hermes.board.auth.repository.UserAccountRepository;
import com.hermes.board.auth.web.AuthUserResponse;
import com.hermes.board.auth.web.AuthUserView;
import com.hermes.board.auth.web.LoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import java.time.ZoneOffset;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
public class AuthService {

  private final UserAccountRepository userAccountRepository;
  private final PasswordEncoder passwordEncoder;
  private final TokenService tokenService;
  private final RefreshSessionService refreshSessionService;

  public AuthService(
    UserAccountRepository userAccountRepository,
    PasswordEncoder passwordEncoder,
    TokenService tokenService,
    RefreshSessionService refreshSessionService
  ) {
    this.userAccountRepository = userAccountRepository;
    this.passwordEncoder = passwordEncoder;
    this.tokenService = tokenService;
    this.refreshSessionService = refreshSessionService;
  }

  public AuthResult login(LoginRequest request, HttpServletRequest httpServletRequest) {
    UserAccount user = userAccountRepository.findByUsername(request.username())
      .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid credentials"));

    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
    }

    UserPrincipal principal = new UserPrincipal(user.getId(), user.getUsername(), user.getRole());
    TokenService.AccessToken accessToken = tokenService.issueAccessToken(principal);
    RefreshSessionService.RefreshSession refreshSession = refreshSessionService.createSession(user, httpServletRequest);

    return new AuthResult(
      new AuthUserResponse(
        accessToken.value(),
        accessToken.expiresAt().atOffset(ZoneOffset.UTC).toString(),
        new AuthUserView(user.getUsername(), user.getRole().name())
      ),
      refreshSession.rawToken()
    );
  }

  public AuthResult refresh(String refreshToken, HttpServletRequest request) {
    UserPrincipal principal = refreshSessionService.getPrincipal(refreshToken);
    RefreshSessionService.RefreshSession rotatedSession = refreshSessionService.rotate(refreshToken, request);
    TokenService.AccessToken accessToken = tokenService.issueAccessToken(principal);

    return new AuthResult(
      new AuthUserResponse(
        accessToken.value(),
        accessToken.expiresAt().atOffset(ZoneOffset.UTC).toString(),
        new AuthUserView(principal.username(), principal.role().name())
      ),
      rotatedSession.rawToken()
    );
  }

  public void logout(String refreshToken) {
    refreshSessionService.revoke(refreshToken);
  }

  public AuthUserView me(UserPrincipal principal) {
    return new AuthUserView(principal.username(), principal.role().name());
  }

  public record AuthResult(AuthUserResponse response, String refreshToken) {
  }
}
