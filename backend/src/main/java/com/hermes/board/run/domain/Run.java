package com.hermes.board.run.domain;

import com.hermes.board.node.domain.Profile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "run")
public class Run {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "profile_id")
  private Profile profile;

  @Column(name = "external_run_id", nullable = false, length = 128)
  private String externalRunId;

  @Column(nullable = false, length = 255)
  private String title;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private RunStatus status;

  @Column(name = "started_at", nullable = false)
  private LocalDateTime startedAt;

  @Column(name = "finished_at")
  private LocalDateTime finishedAt;

  @Column(name = "updated_at")
  private LocalDateTime updatedAt;

  @Column(name = "blocker_reason", length = 255)
  private String blockerReason;

  @Column(name = "source_platform", length = 64)
  private String sourcePlatform;

  @Column(length = 64)
  private String model;

  @Column(length = 64)
  private String provider;

  @Column(name = "duration_ms")
  private Long durationMs;

  @Column(name = "tool_call_count")
  private Integer toolCallCount;

  @Column(name = "child_run_count")
  private Integer childRunCount;

  @Column(name = "estimated_cost_usd", precision = 12, scale = 4)
  private BigDecimal estimatedCostUsd;

  @Column(name = "failure_stage", length = 128)
  private String failureStage;

  @Column(name = "root_cause_category", length = 64)
  private String rootCauseCategory;

  @Column(name = "has_checkpoint", nullable = false)
  private boolean hasCheckpoint;

  @Column(name = "needs_review", nullable = false)
  private boolean needsReview;

  @Column(name = "parent_external_run_id", length = 128)
  private String parentExternalRunId;

  public Long getId() {
    return id;
  }

  public String getParentExternalRunId() {
    return parentExternalRunId;
  }

  public void setParentExternalRunId(String parentExternalRunId) {
    this.parentExternalRunId = parentExternalRunId;
  }

  public Profile getProfile() {
    return profile;
  }

  public void setProfile(Profile profile) {
    this.profile = profile;
  }

  public String getExternalRunId() {
    return externalRunId;
  }

  public void setExternalRunId(String externalRunId) {
    this.externalRunId = externalRunId;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public RunStatus getStatus() {
    return status;
  }

  public void setStatus(RunStatus status) {
    this.status = status;
  }

  public LocalDateTime getStartedAt() {
    return startedAt;
  }

  public void setStartedAt(LocalDateTime startedAt) {
    this.startedAt = startedAt;
  }

  public LocalDateTime getFinishedAt() {
    return finishedAt;
  }

  public void setFinishedAt(LocalDateTime finishedAt) {
    this.finishedAt = finishedAt;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(LocalDateTime updatedAt) {
    this.updatedAt = updatedAt;
  }

  public String getBlockerReason() {
    return blockerReason;
  }

  public void setBlockerReason(String blockerReason) {
    this.blockerReason = blockerReason;
  }

  public String getSourcePlatform() {
    return sourcePlatform;
  }

  public void setSourcePlatform(String sourcePlatform) {
    this.sourcePlatform = sourcePlatform;
  }

  public String getModel() {
    return model;
  }

  public void setModel(String model) {
    this.model = model;
  }

  public String getProvider() {
    return provider;
  }

  public void setProvider(String provider) {
    this.provider = provider;
  }

  public Long getDurationMs() {
    return durationMs;
  }

  public void setDurationMs(Long durationMs) {
    this.durationMs = durationMs;
  }

  public Integer getToolCallCount() {
    return toolCallCount;
  }

  public void setToolCallCount(Integer toolCallCount) {
    this.toolCallCount = toolCallCount;
  }

  public Integer getChildRunCount() {
    return childRunCount;
  }

  public void setChildRunCount(Integer childRunCount) {
    this.childRunCount = childRunCount;
  }

  public BigDecimal getEstimatedCostUsd() {
    return estimatedCostUsd;
  }

  public void setEstimatedCostUsd(BigDecimal estimatedCostUsd) {
    this.estimatedCostUsd = estimatedCostUsd;
  }

  public String getFailureStage() {
    return failureStage;
  }

  public void setFailureStage(String failureStage) {
    this.failureStage = failureStage;
  }

  public String getRootCauseCategory() {
    return rootCauseCategory;
  }

  public void setRootCauseCategory(String rootCauseCategory) {
    this.rootCauseCategory = rootCauseCategory;
  }

  public boolean isHasCheckpoint() {
    return hasCheckpoint;
  }

  public void setHasCheckpoint(boolean hasCheckpoint) {
    this.hasCheckpoint = hasCheckpoint;
  }

  public boolean isNeedsReview() {
    return needsReview;
  }

  public void setNeedsReview(boolean needsReview) {
    this.needsReview = needsReview;
  }
}
