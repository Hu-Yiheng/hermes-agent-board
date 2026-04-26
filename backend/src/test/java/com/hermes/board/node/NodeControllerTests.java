package com.hermes.board.node;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class NodeControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  private HttpServer httpServer;

  @BeforeEach
  void setUp() throws Exception {
    httpServer = HttpServer.create(new InetSocketAddress(0), 0);
    httpServer.createContext("/api/status", exchange -> {
      byte[] body = "{\"status\":\"online\"}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, body.length);
      try (OutputStream output = exchange.getResponseBody()) {
        output.write(body);
      }
    });
    httpServer.createContext("/api/profiles", exchange -> {
      byte[] body = """
        [{"id":"default","name":"Default Profile","status":"ready"},{"id":"ops","name":"Ops Profile","status":"disabled"}]
        """.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, body.length);
      try (OutputStream output = exchange.getResponseBody()) {
        output.write(body);
      }
    });
    httpServer.createContext("/alt/custom/status", exchange -> {
      byte[] body = "{\"status\":\"online\"}".getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, body.length);
      try (OutputStream output = exchange.getResponseBody()) {
        output.write(body);
      }
    });
    httpServer.createContext("/alt/custom/profiles", exchange -> {
      byte[] body = """
        [{"id":"custom","name":"Custom Profile","status":"ready"}]
        """.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, body.length);
      try (OutputStream output = exchange.getResponseBody()) {
        output.write(body);
      }
    });
    httpServer.start();
  }

  @AfterEach
  void tearDown() {
    if (httpServer != null) {
      httpServer.stop(0);
    }
  }

  @Test
  @WithMockUser(username = "operator", roles = "OPERATOR")
  void createListPingAndSyncProfiles() throws Exception {
    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();

    MvcResult create = mockMvc.perform(post("/api/nodes")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {
            "name":"dev-node-1",
            "description":"Primary Hermes node",
            "baseUrl":"%s",
            "accessToken":"local-token",
            "enabled":true,
            "connectorType":"HERMES_DASHBOARD"
          }
        """.formatted(baseUrl)))
      .andExpect(status().isCreated())
      .andExpect(jsonPath("$.name").value("dev-node-1"))
      .andExpect(jsonPath("$.maskedAccessToken").value("****oken"))
      .andReturn();

    JsonNode created = objectMapper.readTree(create.getResponse().getContentAsString());
    long nodeId = created.path("id").asLong();

    mockMvc.perform(get("/api/nodes"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].name").value("dev-node-1"));

    mockMvc.perform(post("/api/nodes/{nodeId}/ping", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.online").value(true));

    mockMvc.perform(post("/api/nodes/{nodeId}/sync-profiles", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.syncedProfiles").value(2))
      .andExpect(jsonPath("$.profiles[0].displayName").exists());

    mockMvc.perform(get("/api/nodes/{nodeId}", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.profiles.length()").value(2))
      .andExpect(jsonPath("$.status").value("ONLINE"));
  }

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void reviewerCannotManageNodes() throws Exception {
    mockMvc.perform(get("/api/nodes"))
      .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "operator", roles = "OPERATOR")
  void connectorConfigOverridesStatusAndProfilePaths() throws Exception {
    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/alt";

    MvcResult create = mockMvc.perform(post("/api/nodes")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {
            "name":"custom-node",
            "description":"Custom connector paths",
            "baseUrl":"%s",
            "accessToken":"local-token",
            "enabled":true,
            "connectorType":"HERMES_DASHBOARD",
            "connectorConfig":"{\\"statusPaths\\":[\\"/custom/status\\"],\\"profilePaths\\":[\\"/custom/profiles\\"]}"
          }
        """.formatted(baseUrl)))
      .andExpect(status().isCreated())
      .andReturn();

    long nodeId = objectMapper.readTree(create.getResponse().getContentAsString()).path("id").asLong();

    mockMvc.perform(post("/api/nodes/{nodeId}/ping", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.online").value(true));

    mockMvc.perform(post("/api/nodes/{nodeId}/sync-profiles", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.syncedProfiles").value(1))
      .andExpect(jsonPath("$.profiles[0].profileKey").value("custom"));
  }

  @Test
  @WithMockUser(username = "operator", roles = "OPERATOR")
  void syncAllReportsStageOutcomesEvenWhenUpstreamHasNoData() throws Exception {
    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/alt";

    MvcResult create = mockMvc.perform(post("/api/nodes")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {
            "name":"sync-all-node",
            "description":"Real Hermes shape",
            "baseUrl":"%s",
            "accessToken":"local-token",
            "enabled":true,
            "connectorType":"HERMES_DASHBOARD",
            "connectorConfig":"{\\"statusPaths\\":[\\"/custom/status\\"],\\"profilePaths\\":[\\"/custom/profiles\\"]}"
          }
        """.formatted(baseUrl)))
      .andExpect(status().isCreated())
      .andReturn();

    long nodeId = objectMapper.readTree(create.getResponse().getContentAsString()).path("id").asLong();

    mockMvc.perform(post("/api/nodes/{nodeId}/sync", nodeId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.nodeId").value(nodeId))
      .andExpect(jsonPath("$.stages.profiles").value("ok"))
      .andExpect(jsonPath("$.stages.runs").value("ok"))
      .andExpect(jsonPath("$.stages.memory").value("ok"))
      .andExpect(jsonPath("$.stages.skills").value("ok"))
      .andExpect(jsonPath("$.stages.automations").value("ok"));
  }
}
