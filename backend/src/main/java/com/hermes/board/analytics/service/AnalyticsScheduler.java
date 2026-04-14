package com.hermes.board.analytics.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsScheduler {

  private final AnalyticsService analyticsService;

  public AnalyticsScheduler(AnalyticsService analyticsService) {
    this.analyticsService = analyticsService;
  }

  @Scheduled(fixedDelay = 3600000)
  public void refreshSnapshots() {
    analyticsService.refreshTodaySnapshot();
  }
}
