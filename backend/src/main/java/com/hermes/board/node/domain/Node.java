package com.hermes.board.node.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "node")
public class Node {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true, length = 100)
  private String name;

  @Column(length = 255)
  private String description;

  @Column(name = "base_url", nullable = false, length = 255)
  private String baseUrl;

  @Column(name = "access_token", nullable = false, length = 255)
  private String accessToken;

  @Column(nullable = false)
  private boolean enabled = true;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private NodeStatus status = NodeStatus.UNKNOWN;

  @Column(name = "last_error", length = 1000)
  private String lastError;

  @Column(name = "last_ping_at")
  private LocalDateTime lastPingAt;

  @Column(name = "last_synced_at")
  private LocalDateTime lastSyncedAt;

  @Column(name = "connector_config", length = 4000)
  private String connectorConfig;

  @Enumerated(EnumType.STRING)
  @Column(name = "connector_type", nullable = false, length = 32)
  private NodeConnectorType connectorType = NodeConnectorType.HERMES_DASHBOARD;

  @OneToMany(mappedBy = "node", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Profile> profiles = new ArrayList<>();

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public void setBaseUrl(String baseUrl) {
    this.baseUrl = baseUrl;
  }

  public String getAccessToken() {
    return accessToken;
  }

  public void setAccessToken(String accessToken) {
    this.accessToken = accessToken;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public NodeStatus getStatus() {
    return status;
  }

  public void setStatus(NodeStatus status) {
    this.status = status;
  }

  public String getLastError() {
    return lastError;
  }

  public void setLastError(String lastError) {
    this.lastError = lastError;
  }

  public LocalDateTime getLastPingAt() {
    return lastPingAt;
  }

  public void setLastPingAt(LocalDateTime lastPingAt) {
    this.lastPingAt = lastPingAt;
  }

  public LocalDateTime getLastSyncedAt() {
    return lastSyncedAt;
  }

  public void setLastSyncedAt(LocalDateTime lastSyncedAt) {
    this.lastSyncedAt = lastSyncedAt;
  }

  public String getConnectorConfig() {
    return connectorConfig;
  }

  public void setConnectorConfig(String connectorConfig) {
    this.connectorConfig = connectorConfig;
  }

  public NodeConnectorType getConnectorType() {
    return connectorType;
  }

  public void setConnectorType(NodeConnectorType connectorType) {
    this.connectorType = connectorType;
  }

  public List<Profile> getProfiles() {
    return profiles;
  }
}
