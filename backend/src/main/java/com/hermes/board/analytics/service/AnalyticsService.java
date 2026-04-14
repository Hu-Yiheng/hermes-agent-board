package com.hermes.board.analytics.service;

import com.hermes.board.analytics.domain.MetricSnapshot;
import com.hermes.board.analytics.repository.MetricSnapshotRepository;
import com.hermes.board.review.repository.ReviewItemRepository;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunStatus;
import com.hermes.board.run.repository.RunRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

  private final RunRepository runRepository;
  private final ReviewItemRepository reviewItemRepository;
  private final MetricSnapshotRepository metricSnapshotRepository;
  private final Clock clock;

  public AnalyticsService(
    RunRepository runRepository,
    ReviewItemRepository reviewItemRepository,
    MetricSnapshotRepository metricSnapshotRepository,
    Clock clock
  ) {
    this.runRepository = runRepository;
    this.reviewItemRepository = reviewItemRepository;
    this.metricSnapshotRepository = metricSnapshotRepository;
    this.clock = clock;
  }

  @Transactional
  public void refreshTodaySnapshot() {
    LocalDate today = LocalDate.now(clock);
    List<Run> runs = runRepository.findAll();
    long runningRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.RUNNING).count();
    long blockedRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.BLOCKED).count();
    long totalRuns = runs.size();
    long succeededRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();

    BigDecimal successRate = totalRuns == 0
      ? BigDecimal.ZERO
      : BigDecimal.valueOf(succeededRuns * 100.0 / totalRuns).setScale(2, RoundingMode.HALF_UP);

    MetricSnapshot snapshot = metricSnapshotRepository.findByMetricDate(today)
      .orElseGet(MetricSnapshot::new);
    snapshot.setMetricDate(today);
    snapshot.setRunningRuns((int) runningRuns);
    snapshot.setBlockedRuns((int) blockedRuns);
    snapshot.setSuccessRate(successRate);
    snapshot.setCostUsd(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
    metricSnapshotRepository.save(snapshot);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> overviewPayload() {
    List<Run> runs = runRepository.findAll();
    long totalRuns = runs.size();
    long succeededRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();

    return Map.of(
      "runningRuns", runs.stream().filter(run -> run.getStatus() == RunStatus.RUNNING).count(),
      "blockedRuns", runs.stream().filter(run -> run.getStatus() == RunStatus.BLOCKED).count(),
      "pendingReviews", reviewItemRepository.findAllByOrderByCreatedAtDesc().stream().filter(item -> "PENDING".equals(item.getStatus())).count(),
      "successRate7d", totalRuns == 0 ? 0 : BigDecimal.valueOf(succeededRuns * 100.0 / totalRuns).setScale(2, RoundingMode.HALF_UP),
      "cost7dUsd", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    );
  }

  @Transactional(readOnly = true)
  public Map<String, Object> analyticsPayload() {
    List<MetricSnapshot> snapshots = metricSnapshotRepository.findTop7ByOrderByMetricDateDesc();
    List<Map<String, Object>> costTrend = snapshots.stream()
      .map(snapshot -> Map.<String, Object>of("date", snapshot.getMetricDate().toString(), "value", snapshot.getCostUsd()))
      .toList();
    List<Map<String, Object>> successTrend = snapshots.stream()
      .map(snapshot -> Map.<String, Object>of("date", snapshot.getMetricDate().toString(), "value", snapshot.getSuccessRate()))
      .toList();

    Map<String, Long> topProfiles = runRepository.findAll().stream()
      .collect(Collectors.groupingBy(
        run -> run.getProfile() == null ? "unknown" : run.getProfile().getDisplayName(),
        Collectors.counting()
      ));

    List<Map<String, Object>> topProfileList = topProfiles.entrySet().stream()
      .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
      .limit(5)
      .map(entry -> Map.<String, Object>of("profileName", entry.getKey(), "runCount", entry.getValue()))
      .toList();

    return Map.of(
      "costTrend", costTrend,
      "successTrend", successTrend,
      "topProfiles", topProfileList,
      "generatedAt", LocalDateTime.now(clock).toString()
    );
  }
}
