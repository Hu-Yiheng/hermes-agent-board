package com.hermes.board.skill.domain;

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
@Table(name = "skill")
public class Skill {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "profile_id")
  private Profile profile;

  @Column(name = "external_skill_id", nullable = false, length = 128)
  private String externalSkillId;

  @Column(nullable = false, length = 128)
  private String name;

  @Column(nullable = false, length = 64)
  private String category;

  @Column(length = 1000)
  private String description;

  @Column(name = "source_type", nullable = false, length = 32)
  private String sourceType;

  @Column(nullable = false)
  private boolean enabled = true;

  @Column(nullable = false)
  private int version = 1;

  @Column(name = "use_count_7d", nullable = false)
  private int useCount7d;

  @Column(name = "use_count_30d", nullable = false)
  private int useCount30d;

  @Column(name = "success_rate_30d", precision = 5, scale = 2)
  private BigDecimal successRate30d;

  @Column(name = "avg_duration_saved_sec")
  private Integer avgDurationSavedSec;

  @Column(name = "avg_cost_saved_usd", precision = 12, scale = 4)
  private BigDecimal avgCostSavedUsd;

  @Column(name = "last_used_at")
  private LocalDateTime lastUsedAt;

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

  public String getExternalSkillId() {
    return externalSkillId;
  }

  public void setExternalSkillId(String externalSkillId) {
    this.externalSkillId = externalSkillId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getSourceType() {
    return sourceType;
  }

  public void setSourceType(String sourceType) {
    this.sourceType = sourceType;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public int getVersion() {
    return version;
  }

  public void setVersion(int version) {
    this.version = version;
  }

  public int getUseCount7d() {
    return useCount7d;
  }

  public void setUseCount7d(int useCount7d) {
    this.useCount7d = useCount7d;
  }

  public int getUseCount30d() {
    return useCount30d;
  }

  public void setUseCount30d(int useCount30d) {
    this.useCount30d = useCount30d;
  }

  public BigDecimal getSuccessRate30d() {
    return successRate30d;
  }

  public void setSuccessRate30d(BigDecimal successRate30d) {
    this.successRate30d = successRate30d;
  }

  public Integer getAvgDurationSavedSec() {
    return avgDurationSavedSec;
  }

  public void setAvgDurationSavedSec(Integer avgDurationSavedSec) {
    this.avgDurationSavedSec = avgDurationSavedSec;
  }

  public BigDecimal getAvgCostSavedUsd() {
    return avgCostSavedUsd;
  }

  public void setAvgCostSavedUsd(BigDecimal avgCostSavedUsd) {
    this.avgCostSavedUsd = avgCostSavedUsd;
  }

  public LocalDateTime getLastUsedAt() {
    return lastUsedAt;
  }

  public void setLastUsedAt(LocalDateTime lastUsedAt) {
    this.lastUsedAt = lastUsedAt;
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
