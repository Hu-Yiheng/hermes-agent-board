package com.hermes.board.auth.web;

import com.hermes.board.auth.service.AuthService;
import com.hermes.board.auth.config.AuthProperties;
import com.hermes.board.auth.service.AuthCookieFactory;
import com.hermes.board.auth.service.CurrentUserService;
import jakarta.validation.Valid;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;
  private final AuthCookieFactory authCookieFactory;
  private final CurrentUserService currentUserService;
  private final AuthProperties authProperties;

  public AuthController(
    AuthService authService,
    AuthCookieFactory authCookieFactory,
    CurrentUserService currentUserService,
    AuthProperties authProperties
  ) {
    this.authService = authService;
    this.authCookieFactory = authCookieFactory;
    this.currentUserService = currentUserService;
    this.authProperties = authProperties;
  }

  @PostMapping("/login")
  public AuthUserResponse login(
    @RequestBody @Valid LoginRequest request,
    HttpServletRequest httpServletRequest,
    HttpServletResponse httpServletResponse
  ) {
    AuthService.AuthResult result = authService.login(request, httpServletRequest);
    authCookieFactory.writeRefreshCookie(httpServletResponse, result.refreshToken());
    return result.response();
  }

  @PostMapping("/refresh")
  public AuthUserResponse refresh(HttpServletRequest request, HttpServletResponse response) {
    String refreshToken = findRefreshToken(request);
    AuthService.AuthResult result = authService.refresh(refreshToken, request);
    authCookieFactory.writeRefreshCookie(response, result.refreshToken());
    return result.response();
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(HttpServletRequest request, HttpServletResponse response) {
    String refreshToken = findRefreshToken(request);
    authService.logout(refreshToken);
    authCookieFactory.clearRefreshCookie(response);
  }

  @GetMapping("/me")
  public AuthUserView me() {
    return authService.me(currentUserService.requireCurrentUser());
  }

  private String findRefreshToken(HttpServletRequest request) {
    if (request.getCookies() == null) {
      throw new ResponseStatusException(UNAUTHORIZED, "Refresh token required");
    }

    for (Cookie cookie : request.getCookies()) {
      if (authProperties.refreshCookieName().equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
        return cookie.getValue();
      }
    }

    throw new ResponseStatusException(UNAUTHORIZED, "Refresh token required");
  }
}
