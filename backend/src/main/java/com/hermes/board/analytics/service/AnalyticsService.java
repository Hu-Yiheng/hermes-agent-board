package com.hermes.board.analytics.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.analytics.domain.MetricSnapshot;
import com.hermes.board.analytics.repository.MetricSnapshotRepository;
import com.hermes.board.connector.LocalFsHermesReader;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.review.repository.ReviewItemRepository;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.domain.RunStatus;
import com.hermes.board.run.repository.RunRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {

  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

  private final RunRepository runRepository;
  private final ReviewItemRepository reviewItemRepository;
  private final MetricSnapshotRepository metricSnapshotRepository;
  private final MemoryEntryRepository memoryEntryRepository;
  private final NodeRepository nodeRepository;
  private final ProfileRepository profileRepository;
  private final LocalFsHermesReader localFsReader;
  private final ObjectMapper objectMapper;
  private final com.hermes.board.shared.config.BudgetService budgetService;
  private final Clock clock;

  public AnalyticsService(
    RunRepository runRepository,
    ReviewItemRepository reviewItemRepository,
    MetricSnapshotRepository metricSnapshotRepository,
    MemoryEntryRepository memoryEntryRepository,
    NodeRepository nodeRepository,
    ProfileRepository profileRepository,
    LocalFsHermesReader localFsReader,
    ObjectMapper objectMapper,
    com.hermes.board.shared.config.BudgetService budgetService,
    Clock clock
  ) {
    this.runRepository = runRepository;
    this.reviewItemRepository = reviewItemRepository;
    this.metricSnapshotRepository = metricSnapshotRepository;
    this.memoryEntryRepository = memoryEntryRepository;
    this.nodeRepository = nodeRepository;
    this.profileRepository = profileRepository;
    this.localFsReader = localFsReader;
    this.objectMapper = objectMapper;
    this.budgetService = budgetService;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> toolStatsPayload() {
    java.util.Map<String, int[]> aggregate = new java.util.LinkedHashMap<>();
    java.util.Map<String, Long> totalDurationByTool = new java.util.HashMap<>();
    java.util.Map<String, java.util.List<String>> samples = new java.util.HashMap<>();

    for (Node node : nodeRepository.findAll()) {
      String home = nodeFsHome(node);
      if (home == null || home.isBlank()) {
        continue;
      }
      for (LocalFsHermesReader.ToolStat stat : localFsReader.aggregateToolStats(home)) {
        int[] bucket = aggregate.computeIfAbsent(stat.tool(), k -> new int[2]);
        bucket[0] += stat.totalCalls();
        bucket[1] += stat.failureCount();
        totalDurationByTool.merge(stat.tool(),
          stat.avgDurationMs() * (long) stat.totalCalls(), Long::sum);
        java.util.List<String> existing = samples.computeIfAbsent(stat.tool(), k -> new java.util.ArrayList<>());
        for (String sample : stat.errorSamples()) {
          if (existing.size() < 3 && !existing.contains(sample)) {
            existing.add(sample);
          }
        }
      }
    }

    List<Map<String, Object>> rows = new java.util.ArrayList<>();
    for (java.util.Map.Entry<String, int[]> entry : aggregate.entrySet()) {
      int total = entry.getValue()[0];
      int failures = entry.getValue()[1];
      long durationSum = totalDurationByTool.getOrDefault(entry.getKey(), 0L);
      double successRate = total == 0 ? 0.0 : (total - failures) * 100.0 / total;
      long avgDuration = total == 0 ? 0L : durationSum / total;
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("tool", entry.getKey());
      row.put("totalCalls", total);
      row.put("failureCount", failures);
      row.put("successRate", BigDecimal.valueOf(successRate).setScale(2, RoundingMode.HALF_UP));
      row.put("avgDurationMs", avgDuration);
      row.put("errorSamples", samples.getOrDefault(entry.getKey(), java.util.List.of()));
      rows.add(row);
    }
    rows.sort((a, b) -> Integer.compare(((Number) b.get("totalCalls")).intValue(),
      ((Number) a.get("totalCalls")).intValue()));
    return rows;
  }

  private String nodeFsHome(Node node) {
    String raw = node.getConnectorConfig();
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      JsonNode parsed = objectMapper.readTree(raw);
      JsonNode home = parsed.path("localFsHome");
      return home.isTextual() ? home.asText() : null;
    } catch (Exception exception) {
      return null;
    }
  }

  @Transactional
  public void refreshTodaySnapshot() {
    LocalDate today = LocalDate.now(clock);
    List<Run> runs = runRepository.findAll();
    long runningRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.RUNNING).count();
    long blockedRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.BLOCKED).count();
    long failedRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.FAILED).count();
    long succeededRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
    long takeoverRuns = runs.stream().filter(Run::isNeedsReview).count();
    long totalRuns = runs.size();

    BigDecimal successRate = percentage(succeededRuns, totalRuns);
    BigDecimal totalCost = sumCost(runs);
    BigDecimal costPerSuccess = succeededRuns == 0
      ? null
      : totalCost.divide(BigDecimal.valueOf(succeededRuns), 4, RoundingMode.HALF_UP);

    MetricSnapshot snapshot = metricSnapshotRepository.findByMetricDate(today)
      .orElseGet(MetricSnapshot::new);
    snapshot.setMetricDate(today);
    snapshot.setRunningRuns((int) runningRuns);
    snapshot.setBlockedRuns((int) blockedRuns);
    snapshot.setSuccessRate(successRate);
    snapshot.setCostUsd(totalCost.setScale(2, RoundingMode.HALF_UP));
    snapshot.setTotalRuns((int) totalRuns);
    snapshot.setSucceededRuns((int) succeededRuns);
    snapshot.setFailedRuns((int) failedRuns);
    snapshot.setTakeoverRuns((int) takeoverRuns);
    snapshot.setCostPerSuccess(costPerSuccess);
    metricSnapshotRepository.save(snapshot);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> overviewPayload(Long profileId, int days) {
    int window = days <= 0 ? 7 : days;
    LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(window);
    List<Run> allRuns = runRepository.findAll().stream()
      .filter(run -> profileMatches(run, profileId))
      .toList();

    List<Run> windowedRuns = allRuns.stream()
      .filter(run -> run.getStartedAt() != null && run.getStartedAt().isAfter(cutoff))
      .toList();

    long runningRuns = allRuns.stream().filter(run -> run.getStatus() == RunStatus.RUNNING).count();
    long blockedRuns = allRuns.stream().filter(run -> run.getStatus() == RunStatus.BLOCKED).count();
    long succeededRuns = windowedRuns.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
    long takeoverRuns = windowedRuns.stream().filter(Run::isNeedsReview).count();
    long pendingReviews = reviewItemRepository.findAllByOrderByCreatedAtDesc().stream()
      .filter(item -> "PENDING".equals(item.getStatus()))
      .count();

    BigDecimal successRate = percentage(succeededRuns, windowedRuns.size());
    BigDecimal humanTakeoverRate = percentage(takeoverRuns, windowedRuns.size());
    BigDecimal totalCost = sumCost(windowedRuns).setScale(2, RoundingMode.HALF_UP);
    BigDecimal costPerSuccess = succeededRuns == 0
      ? null
      : sumCost(windowedRuns).divide(BigDecimal.valueOf(succeededRuns), 4, RoundingMode.HALF_UP);

    long onlineNodes = nodeRepository.findAll().stream().filter(node -> node.getStatus() == NodeStatus.ONLINE).count();
    long totalNodes = nodeRepository.count();
    String gatewayStatus = totalNodes == 0
      ? "offline"
      : onlineNodes == totalNodes ? "online" : onlineNodes == 0 ? "offline" : "degraded";

    String topErrorCategory = windowedRuns.stream()
      .filter(run -> run.getStatus() == RunStatus.FAILED)
      .map(run -> run.getRootCauseCategory() == null ? "unknown" : run.getRootCauseCategory())
      .collect(Collectors.groupingBy(category -> category, Collectors.counting()))
      .entrySet().stream()
      .max(Map.Entry.comparingByValue())
      .map(Map.Entry::getKey)
      .orElse(null);

    List<Map<String, Object>> profileHealth = profileRepository.findAll().stream()
      .filter(profile -> profileId == null || Objects.equals(profile.getId(), profileId))
      .map(profile -> {
        List<Run> profileRuns = windowedRuns.stream().filter(run -> run.getProfile() != null && Objects.equals(run.getProfile().getId(), profile.getId())).toList();
        long profileSucceeded = profileRuns.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("profileId", profile.getId());
        entry.put("profileName", profile.getDisplayName());
        entry.put("nodeName", profile.getNode() != null ? profile.getNode().getName() : null);
        entry.put("status", profile.getStatus().name());
        entry.put("runCount", profileRuns.size());
        entry.put("successRate", percentage(profileSucceeded, profileRuns.size()));
        entry.put("blockedRuns", profileRuns.stream().filter(run -> run.getStatus() == RunStatus.BLOCKED).count());
        entry.put("costUsd", sumCost(profileRuns).setScale(2, RoundingMode.HALF_UP));
        return entry;
      })
      .sorted(Comparator.comparingLong((Map<String, Object> m) -> ((Number) m.get("runCount")).longValue()).reversed())
      .limit(10)
      .toList();

    List<Map<String, Object>> recentIncidents = allRuns.stream()
      .filter(run -> run.getStatus() == RunStatus.FAILED || run.getStatus() == RunStatus.BLOCKED)
      .sorted(Comparator.comparing(Run::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
      .limit(8)
      .map(run -> {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("runId", run.getId());
        entry.put("title", run.getTitle());
        entry.put("status", run.getStatus().name());
        entry.put("profileName", run.getProfile() != null ? run.getProfile().getDisplayName() : null);
        entry.put("blockerReason", run.getBlockerReason());
        entry.put("rootCauseCategory", run.getRootCauseCategory());
        entry.put("updatedAt", run.getUpdatedAt());
        return entry;
      })
      .toList();

    List<Map<String, Object>> promoteCandidates = allRuns.stream()
      .filter(run -> run.getStatus() == RunStatus.SUCCEEDED && run.isHasCheckpoint())
      .sorted(Comparator.comparing(Run::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
      .limit(8)
      .map(run -> {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("runId", run.getId());
        entry.put("title", run.getTitle());
        entry.put("profileName", run.getProfile() != null ? run.getProfile().getDisplayName() : null);
        entry.put("toolCallCount", run.getToolCallCount());
        entry.put("estimatedCostUsd", run.getEstimatedCostUsd());
        return entry;
      })
      .toList();

    List<Map<String, Object>> liveTicker = allRuns.stream()
      .filter(run -> run.getStatus() == RunStatus.RUNNING)
      .sorted(Comparator.comparing(Run::getStartedAt, Comparator.nullsLast(Comparator.reverseOrder())))
      .limit(10)
      .map(run -> {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("runId", run.getId());
        entry.put("title", run.getTitle());
        entry.put("profileName", run.getProfile() != null ? run.getProfile().getDisplayName() : null);
        entry.put("startedAt", run.getStartedAt());
        entry.put("model", run.getModel());
        return entry;
      })
      .toList();

    List<MetricSnapshot> snapshots = metricSnapshotRepository
      .findAllByMetricDateGreaterThanEqualOrderByMetricDateAsc(LocalDate.now(clock).minusDays(window));
    List<Map<String, Object>> costTrend = snapshots.stream()
      .map(snapshot -> Map.<String, Object>of(
        "date", snapshot.getMetricDate().toString(),
        "value", snapshot.getCostUsd()
      ))
      .toList();
    List<Map<String, Object>> successTrend = snapshots.stream()
      .map(snapshot -> Map.<String, Object>of(
        "date", snapshot.getMetricDate().toString(),
        "value", snapshot.getSuccessRate()
      ))
      .toList();

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("gatewayStatus", gatewayStatus);
    payload.put("runningRuns", runningRuns);
    payload.put("blockedRuns", blockedRuns);
    payload.put("pendingReviews", pendingReviews);
    payload.put("successRate7d", successRate);
    payload.put("humanTakeoverRate7d", humanTakeoverRate);
    payload.put("cost7dUsd", totalCost);
    payload.put("costPerSuccess7d", costPerSuccess);
    payload.put("topErrorCategory", topErrorCategory);
    payload.put("topReusedSkill", null);
    payload.put("memoryConflicts", memoryEntryRepository.findAll().stream().filter(entry -> "CONFLICT".equalsIgnoreCase(entry.getStatus())).count());
    payload.put("profileHealth", profileHealth);
    payload.put("recentIncidents", recentIncidents);
    payload.put("promoteCandidates", promoteCandidates);
    payload.put("liveTicker", liveTicker);
    payload.put("costTrend", costTrend);
    payload.put("successTrend", successTrend);
    payload.put("generatedAt", LocalDateTime.now(clock).toString());
    payload.put("budget", budgetService == null ? Map.of() : budgetService.currentBudget());
    return payload;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> analyticsPayload(Long profileId, int days) {
    int window = days <= 0 ? 30 : days;
    LocalDate from = LocalDate.now(clock).minusDays(window);
    LocalDateTime cutoff = from.atStartOfDay();

    List<Run> runs = runRepository.findAll().stream()
      .filter(run -> profileMatches(run, profileId))
      .filter(run -> run.getStartedAt() != null && !run.getStartedAt().isBefore(cutoff))
      .toList();

    long runCount = runs.size();
    long succeededRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
    long failedRuns = runs.stream().filter(run -> run.getStatus() == RunStatus.FAILED).count();
    long takeoverRuns = runs.stream().filter(Run::isNeedsReview).count();
    BigDecimal totalCost = sumCost(runs).setScale(2, RoundingMode.HALF_UP);
    BigDecimal costPerSuccess = succeededRuns == 0 ? null
      : sumCost(runs).divide(BigDecimal.valueOf(succeededRuns), 4, RoundingMode.HALF_UP);

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("runCount", runCount);
    summary.put("succeededRuns", succeededRuns);
    summary.put("failedRuns", failedRuns);
    summary.put("successRate", percentage(succeededRuns, runCount));
    summary.put("humanTakeoverRate", percentage(takeoverRuns, runCount));
    summary.put("totalCostUsd", totalCost);
    summary.put("costPerSuccessUsd", costPerSuccess);

    Map<LocalDate, List<Run>> dailyRuns = runs.stream()
      .collect(Collectors.groupingBy(run -> run.getStartedAt().toLocalDate(), LinkedHashMap::new, Collectors.toList()));

    List<Map<String, Object>> daily = dailyRuns.entrySet().stream()
      .sorted(Map.Entry.comparingByKey())
      .map(entry -> {
        long succeeded = entry.getValue().stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
        BigDecimal cost = sumCost(entry.getValue()).setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("date", entry.getKey().toString());
        map.put("runCount", entry.getValue().size());
        map.put("successRate", percentage(succeeded, entry.getValue().size()));
        map.put("costUsd", cost);
        return map;
      })
      .toList();

    List<Map<String, Object>> profiles = runs.stream()
      .filter(run -> run.getProfile() != null)
      .collect(Collectors.groupingBy(run -> run.getProfile().getId()))
      .entrySet().stream()
      .map(entry -> {
        List<Run> profileRuns = entry.getValue();
        long succeeded = profileRuns.stream().filter(run -> run.getStatus() == RunStatus.SUCCEEDED).count();
        long takeover = profileRuns.stream().filter(Run::isNeedsReview).count();
        BigDecimal profileCost = sumCost(profileRuns).setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("profileId", entry.getKey());
        map.put("profileName", profileRuns.get(0).getProfile().getDisplayName());
        map.put("runCount", profileRuns.size());
        map.put("successRate", percentage(succeeded, profileRuns.size()));
        map.put("humanTakeoverRate", percentage(takeover, profileRuns.size()));
        map.put("costUsd", profileCost);
        return map;
      })
      .sorted(Comparator.comparingLong((Map<String, Object> m) -> ((Number) m.get("runCount")).longValue()).reversed())
      .toList();

    List<Map<String, Object>> errorCategories = runs.stream()
      .filter(run -> run.getStatus() == RunStatus.FAILED)
      .collect(Collectors.groupingBy(run -> run.getRootCauseCategory() == null ? "unknown" : run.getRootCauseCategory(), Collectors.counting()))
      .entrySet().stream()
      .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
      .map(entry -> Map.<String, Object>of("category", entry.getKey(), "count", entry.getValue()))
      .toList();

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("summary", summary);
    payload.put("daily", daily);
    payload.put("profiles", profiles);
    payload.put("errorCategories", errorCategories);
    payload.put("generatedAt", LocalDateTime.now(clock).toString());
    return payload;
  }

  private boolean profileMatches(Run run, Long profileId) {
    if (profileId == null) {
      return true;
    }
    return run.getProfile() != null && Objects.equals(run.getProfile().getId(), profileId);
  }

  private BigDecimal percentage(long numerator, long denominator) {
    if (denominator == 0) {
      return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
    return BigDecimal.valueOf(numerator).multiply(HUNDRED).divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
  }

  private BigDecimal sumCost(List<Run> runs) {
    return runs.stream()
      .map(Run::getEstimatedCostUsd)
      .filter(Objects::nonNull)
      .reduce(BigDecimal.ZERO, BigDecimal::add);
  }
}
