package com.hermes.board.analytics.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/overview")
public class OverviewController {

  @GetMapping
  public Map<String, Object> overview() {
    return Map.of(
      "runningRuns", 0,
      "blockedRuns", 0,
      "pendingReviews", 0,
      "successRate7d", 0,
      "cost7dUsd", 0
    );
  }
}
