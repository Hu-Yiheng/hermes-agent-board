package com.hermes.board.user.web;

import com.hermes.board.user.service.UserManagementService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserManagementController {

  private final UserManagementService userManagementService;

  public UserManagementController(UserManagementService userManagementService) {
    this.userManagementService = userManagementService;
  }

  @GetMapping
  @PreAuthorize("hasRole('ADMIN')")
  public List<UserAccountResponse> listUsers() {
    return userManagementService.listUsers();
  }

  @PatchMapping("/{userId}/role")
  @PreAuthorize("hasRole('ADMIN')")
  public UserAccountResponse updateRole(@PathVariable Long userId, @RequestBody UpdateUserRoleRequest request) {
    return userManagementService.updateRole(userId, request);
  }
}
