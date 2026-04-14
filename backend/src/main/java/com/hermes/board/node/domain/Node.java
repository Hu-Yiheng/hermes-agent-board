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

  @Column(name = "base_url", nullable = false, length = 255)
  private String baseUrl;

  @Column(name = "access_token", nullable = false, length = 255)
  private String accessToken;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private NodeStatus status = NodeStatus.UNKNOWN;

  @Column(name = "last_synced_at")
  private LocalDateTime lastSyncedAt;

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

  public NodeStatus getStatus() {
    return status;
  }

  public void setStatus(NodeStatus status) {
    this.status = status;
  }

  public LocalDateTime getLastSyncedAt() {
    return lastSyncedAt;
  }

  public void setLastSyncedAt(LocalDateTime lastSyncedAt) {
    this.lastSyncedAt = lastSyncedAt;
  }

  public List<Profile> getProfiles() {
    return profiles;
  }
}
