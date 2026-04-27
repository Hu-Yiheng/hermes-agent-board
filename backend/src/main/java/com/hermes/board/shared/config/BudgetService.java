package com.hermes.board.shared.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hermes.board.run.domain.Run;
import com.hermes.board.run.repository.RunRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetService {

  public static final String SETTING_KEY = "budget";

  private final AppSettingRepository repository;
  private final RunRepository runRepository;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public BudgetService(AppSettingRepository repository, RunRepository runRepository, ObjectMapper objectMapper, Clock clock) {
    this.repository = repository;
    this.runRepository = runRepository;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> currentBudget() {
    BudgetLimits limits = readLimits();
    LocalDateTime now = LocalDateTime.now(clock);
    LocalDateTime dayStart = now.toLocalDate().atStartOfDay();
    LocalDateTime weekStart = dayStart.minusDays(7);
    LocalDateTime monthStart = dayStart.minusDays(30);

    List<Run> runs = runRepository.findAll();
    BigDecimal dailySpend = sumCost(runs, dayStart);
    BigDecimal weeklySpend = sumCost(runs, weekStart);
    BigDecimal monthlySpend = sumCost(runs, monthStart);

    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("dailyLimitUsd", limits.dailyLimitUsd());
    payload.put("weeklyLimitUsd", limits.weeklyLimitUsd());
    payload.put("monthlyLimitUsd", limits.monthlyLimitUsd());
    payload.put("dailySpendUsd", dailySpend);
    payload.put("weeklySpendUsd", weeklySpend);
    payload.put("monthlySpendUsd", monthlySpend);
    payload.put("dailyUtilization", utilization(dailySpend, limits.dailyLimitUsd()));
    payload.put("weeklyUtilization", utilization(weeklySpend, limits.weeklyLimitUsd()));
    payload.put("monthlyUtilization", utilization(monthlySpend, limits.monthlyLimitUsd()));
    payload.put("alertThresholds", limits.alertThresholds());
    payload.put("severity", severity(dailySpend, weeklySpend, monthlySpend, limits));
    return payload;
  }

  @Transactional
  public Map<String, Object> updateBudget(BudgetLimits update) {
    BudgetLimits sanitized = new BudgetLimits(
      sanitize(update.dailyLimitUsd()),
      sanitize(update.weeklyLimitUsd()),
      sanitize(update.monthlyLimitUsd()),
      update.alertThresholds() == null || update.alertThresholds().isEmpty()
        ? List.of(50, 80, 95)
        : update.alertThresholds()
    );
    ObjectNode node = objectMapper.createObjectNode();
    if (sanitized.dailyLimitUsd() != null) {
      node.put("dailyLimitUsd", sanitized.dailyLimitUsd());
    }
    if (sanitized.weeklyLimitUsd() != null) {
      node.put("weeklyLimitUsd", sanitized.weeklyLimitUsd());
    }
    if (sanitized.monthlyLimitUsd() != null) {
      node.put("monthlyLimitUsd", sanitized.monthlyLimitUsd());
    }
    node.putPOJO("alertThresholds", sanitized.alertThresholds());

    AppSetting setting = repository.findById(SETTING_KEY).orElseGet(() -> {
      AppSetting created = new AppSetting();
      created.setKey(SETTING_KEY);
      return created;
    });
    setting.setValue(node.toString());
    setting.setUpdatedAt(LocalDateTime.now(clock));
    repository.save(setting);
    return currentBudget();
  }

  private BudgetLimits readLimits() {
    return repository.findById(SETTING_KEY).map(setting -> {
      try {
        JsonNode node = objectMapper.readTree(setting.getValue());
        Double daily = node.has("dailyLimitUsd") && node.get("dailyLimitUsd").isNumber()
          ? node.get("dailyLimitUsd").asDouble() : null;
        Double weekly = node.has("weeklyLimitUsd") && node.get("weeklyLimitUsd").isNumber()
          ? node.get("weeklyLimitUsd").asDouble() : null;
        Double monthly = node.has("monthlyLimitUsd") && node.get("monthlyLimitUsd").isNumber()
          ? node.get("monthlyLimitUsd").asDouble() : null;
        java.util.List<Integer> tmp = new java.util.ArrayList<>();
        if (node.has("alertThresholds") && node.get("alertThresholds").isArray()) {
          node.get("alertThresholds").forEach(t -> {
            if (t.isInt()) {
              tmp.add(t.asInt());
            }
          });
        }
        List<Integer> thresholds = tmp.isEmpty() ? List.of(50, 80, 95) : List.copyOf(tmp);
        return new BudgetLimits(daily, weekly, monthly, thresholds);
      } catch (Exception ignored) {
        return defaults();
      }
    }).orElseGet(this::defaults);
  }

  private BudgetLimits defaults() {
    return new BudgetLimits(null, null, null, List.of(50, 80, 95));
  }

  private Double sanitize(Double value) {
    if (value == null) {
      return null;
    }
    if (value < 0 || Double.isNaN(value) || Double.isInfinite(value)) {
      return null;
    }
    return value;
  }

  private BigDecimal sumCost(List<Run> runs, LocalDateTime since) {
    BigDecimal sum = BigDecimal.ZERO;
    for (Run run : runs) {
      if (run.getEstimatedCostUsd() == null) {
        continue;
      }
      LocalDateTime when = run.getStartedAt() != null ? run.getStartedAt() : run.getUpdatedAt();
      if (when == null || !when.isAfter(since)) {
        continue;
      }
      sum = sum.add(run.getEstimatedCostUsd());
    }
    return sum.setScale(4, RoundingMode.HALF_UP);
  }

  private BigDecimal utilization(BigDecimal spend, Double limit) {
    if (limit == null || limit <= 0) {
      return null;
    }
    return spend.multiply(BigDecimal.valueOf(100))
      .divide(BigDecimal.valueOf(limit), 2, RoundingMode.HALF_UP);
  }

  private String severity(BigDecimal daily, BigDecimal weekly, BigDecimal monthly, BudgetLimits limits) {
    BigDecimal best = BigDecimal.ZERO;
    Double[] caps = {limits.dailyLimitUsd(), limits.weeklyLimitUsd(), limits.monthlyLimitUsd()};
    BigDecimal[] spends = {daily, weekly, monthly};
    for (int i = 0; i < caps.length; i++) {
      if (caps[i] == null || caps[i] <= 0) {
        continue;
      }
      BigDecimal pct = spends[i].multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(caps[i]), 2, RoundingMode.HALF_UP);
      if (pct.compareTo(best) > 0) {
        best = pct;
      }
    }
    int worst = best.intValue();
    int critical = limits.alertThresholds().stream().mapToInt(Integer::intValue).max().orElse(95);
    int warning = limits.alertThresholds().stream().mapToInt(Integer::intValue).filter(x -> x < critical).max().orElse(80);
    int notice = limits.alertThresholds().stream().mapToInt(Integer::intValue).filter(x -> x < warning).max().orElse(50);
    if (Objects.equals(0, worst)) {
      return "ok";
    }
    if (worst >= critical) {
      return "critical";
    }
    if (worst >= warning) {
      return "warning";
    }
    if (worst >= notice) {
      return "notice";
    }
    return "ok";
  }

  public record BudgetLimits(
    Double dailyLimitUsd,
    Double weeklyLimitUsd,
    Double monthlyLimitUsd,
    List<Integer> alertThresholds
  ) {
  }
}
