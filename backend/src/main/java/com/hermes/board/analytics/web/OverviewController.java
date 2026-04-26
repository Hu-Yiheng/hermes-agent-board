package com.hermes.board.analytics.web;

import com.hermes.board.analytics.service.AnalyticsService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/overview")
public class OverviewController {

  private final AnalyticsService analyticsService;

  public OverviewController(AnalyticsService analyticsService) {
    this.analyticsService = analyticsService;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public Map<String, Object> overview(
    @RequestParam(required = false) Long profileId,
    @RequestParam(defaultValue = "7") int days
  ) {
    analyticsService.refreshTodaySnapshot();
    return analyticsService.overviewPayload(profileId, days);
  }
}
