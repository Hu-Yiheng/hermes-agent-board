package com.hermes.board.shared.config;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings/budget")
public class BudgetController {

  private final BudgetService budgetService;

  public BudgetController(BudgetService budgetService) {
    this.budgetService = budgetService;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public Map<String, Object> current() {
    return budgetService.currentBudget();
  }

  @PutMapping
  @PreAuthorize("hasAnyRole('ADMIN')")
  public Map<String, Object> update(@RequestBody BudgetService.BudgetLimits payload) {
    return budgetService.updateBudget(payload);
  }
}
