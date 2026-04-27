package com.hermes.board.analytics.web;

import com.hermes.board.analytics.service.AnalyticsService;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

  private final AnalyticsService analyticsService;

  public AnalyticsController(AnalyticsService analyticsService) {
    this.analyticsService = analyticsService;
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public Map<String, Object> analytics(
    @RequestParam(required = false) Long profileId,
    @RequestParam(defaultValue = "30") int days
  ) {
    analyticsService.refreshTodaySnapshot();
    return analyticsService.analyticsPayload(profileId, days);
  }

  @GetMapping("/tools")
  @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'REVIEWER')")
  public java.util.List<Map<String, Object>> tools() {
    return analyticsService.toolStatsPayload();
  }
}
