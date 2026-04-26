package com.hermes.board.user.service;

import com.hermes.board.auth.domain.Role;
import com.hermes.board.auth.domain.UserAccount;
import com.hermes.board.auth.repository.UserAccountRepository;
import com.hermes.board.user.web.UpdateUserRoleRequest;
import com.hermes.board.user.web.UserAccountResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class UserManagementService {

  private final UserAccountRepository userAccountRepository;

  public UserManagementService(UserAccountRepository userAccountRepository) {
    this.userAccountRepository = userAccountRepository;
  }

  @Transactional(readOnly = true)
  public List<UserAccountResponse> listUsers() {
    return userAccountRepository.findAll().stream()
      .map(this::toResponse)
      .toList();
  }

  @Transactional
  public UserAccountResponse updateRole(Long userId, UpdateUserRoleRequest request) {
    UserAccount user = userAccountRepository.findById(userId)
      .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    user.setRole(Role.valueOf(request.role().toUpperCase()));
    return toResponse(userAccountRepository.save(user));
  }

  private UserAccountResponse toResponse(UserAccount user) {
    return new UserAccountResponse(user.getId(), user.getUsername(), user.getRole().name());
  }
}
