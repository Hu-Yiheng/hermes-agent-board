package com.hermes.board.auth.service;

import com.hermes.board.auth.domain.UserAccount;
import com.hermes.board.auth.repository.UserAccountRepository;
import com.hermes.board.auth.web.AuthUserResponse;
import com.hermes.board.auth.web.LoginRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
public class AuthService {

  private final UserAccountRepository userAccountRepository;

  public AuthService(UserAccountRepository userAccountRepository) {
    this.userAccountRepository = userAccountRepository;
  }

  public AuthUserResponse login(LoginRequest request) {
    UserAccount user = userAccountRepository.findByUsername(request.username())
      .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid credentials"));

    if (!user.getPasswordHash().equals(request.password())) {
      throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
    }

    return new AuthUserResponse(user.getUsername(), user.getRole().name(), "dev-" + user.getUsername() + "-token");
  }
}
