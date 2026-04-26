package com.hermes.board.automation.domain;

import com.hermes.board.node.domain.Profile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "automation")
public class Automation {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "profile_id")
  private Profile profile;

  @Column(name = "external_job_id", nullable = false, length = 128)
  private String externalJobId;

  @Column(nullable = false, length = 128)
  private String name;

  @Column(nullable = false, length = 128)
  private String schedule;

  @Column(nullable = false, length = 32)
  private String state = "ACTIVE";

  @Column(length = 4000)
  private String prompt;

  @Column(length = 64)
  private String deliver;

  @Column(name = "last_run_at")
  private LocalDateTime lastRunAt;

  @Column(name = "next_run_at")
  private LocalDateTime nextRunAt;

  @Column(name = "success_rate_30d", precision = 5, scale = 2)
  private BigDecimal successRate30d;

  @Column(name = "avg_duration_ms")
  private Long avgDurationMs;

  @Column(name = "avg_cost_usd", precision = 12, scale = 4)
  private BigDecimal avgCostUsd;

  @Column(name = "self_contained_score")
  private Integer selfContainedScore;

  @Column(name = "delivery_health")
  private Integer deliveryHealth;

  @Column(name = "overlap_risk")
  private Integer overlapRisk;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  public Long getId() {
    return id;
  }

  public Profile getProfile() {
    return profile;
  }

  public void setProfile(Profile profile) {
    this.profile = profile;
  }

  public String getExternalJobId() {
    return externalJobId;
  }

  public void setExternalJobId(String externalJobId) {
    this.externalJobId = externalJobId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getSchedule() {
    return schedule;
  }

  public void setSchedule(String schedule) {
    this.schedule = schedule;
  }

  public String getState() {
    return state;
  }

  public void setState(String state) {
    this.state = state;
  }

  public String getPrompt() {
    return prompt;
  }

  public void setPrompt(String prompt) {
    this.prompt = prompt;
  }

  public String getDeliver() {
    return deliver;
  }

  public void setDeliver(String deliver) {
    this.deliver = deliver;
  }

  public LocalDateTime getLastRunAt() {
    return lastRunAt;
  }

  public void setLastRunAt(LocalDateTime lastRunAt) {
    this.lastRunAt = lastRunAt;
  }

  public LocalDateTime getNextRunAt() {
    return nextRunAt;
  }

  public void setNextRunAt(LocalDateTime nextRunAt) {
    this.nextRunAt = nextRunAt;
  }

  public BigDecimal getSuccessRate30d() {
    return successRate30d;
  }

  public void setSuccessRate30d(BigDecimal successRate30d) {
    this.successRate30d = successRate30d;
  }

  public Long getAvgDurationMs() {
    return avgDurationMs;
  }

  public void setAvgDurationMs(Long avgDurationMs) {
    this.avgDurationMs = avgDurationMs;
  }

  public BigDecimal getAvgCostUsd() {
    return avgCostUsd;
  }

  public void setAvgCostUsd(BigDecimal avgCostUsd) {
    this.avgCostUsd = avgCostUsd;
  }

  public Integer getSelfContainedScore() {
    return selfContainedScore;
  }

  public void setSelfContainedScore(Integer selfContainedScore) {
    this.selfContainedScore = selfContainedScore;
  }

  public Integer getDeliveryHealth() {
    return deliveryHealth;
  }

  public void setDeliveryHealth(Integer deliveryHealth) {
    this.deliveryHealth = deliveryHealth;
  }

  public Integer getOverlapRisk() {
    return overlapRisk;
  }

  public void setOverlapRisk(Integer overlapRisk) {
    this.overlapRisk = overlapRisk;
  }

  public LocalDateTime getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(LocalDateTime updatedAt) {
    this.updatedAt = updatedAt;
  }
}
