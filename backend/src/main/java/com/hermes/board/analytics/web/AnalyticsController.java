package com.hermes.board.analytics.web;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

  @GetMapping
  public Map<String, Object> analytics() {
    return Map.of(
      "costTrend", List.of(),
      "successTrend", List.of(),
      "topProfiles", List.of()
    );
  }
}
