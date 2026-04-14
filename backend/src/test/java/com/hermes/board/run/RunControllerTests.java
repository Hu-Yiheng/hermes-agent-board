package com.hermes.board.run;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.node.service.NodeService;
import com.hermes.board.node.web.CreateNodeRequest;
import com.hermes.board.node.web.NodeResponse;
import com.hermes.board.run.service.RunSyncService;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RunControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private NodeService nodeService;

  @Autowired
  private RunSyncService runSyncService;

  @Autowired
  private ObjectMapper objectMapper;

  private HttpServer httpServer;

  @BeforeEach
  void setUp() throws Exception {
    httpServer = HttpServer.create(new InetSocketAddress(0), 0);
    httpServer.createContext("/api/profiles", exchange -> writeJson(exchange, """
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """));
    httpServer.createContext("/api/runs", exchange -> writeJson(exchange, """
      [{
        "id":"run-1",
        "title":"Demo Run",
        "status":"SUCCEEDED",
        "startedAt":"2026-04-14T07:00:00Z",
        "finishedAt":"2026-04-14T07:05:00Z",
        "updatedAt":"2026-04-14T07:05:00Z"
      }]
      """));
    httpServer.createContext("/api/runs/run-1", exchange -> writeJson(exchange, """
      {
        "id":"run-1",
        "title":"Demo Run",
        "status":"SUCCEEDED",
        "timeline":[
          {"timestamp":"2026-04-14T07:00:00Z","category":"system","message":"started"},
          {"timestamp":"2026-04-14T07:05:00Z","category":"system","message":"completed"}
        ]
      }
      """));
    httpServer.createContext("/api/runs/run-1/logs", exchange -> writeJson(exchange, """
      [{"timestamp":"2026-04-14T07:01:00Z","level":"INFO","message":"step 1"}]
      """));
    httpServer.createContext("/api/runs/run-1/checkpoints", exchange -> writeJson(exchange, """
      [{"id":"cp-1","createdAt":"2026-04-14T07:02:00Z","summary":"checkpoint saved"}]
      """));
    httpServer.createContext("/api/status", exchange -> writeJson(exchange, "{\"status\":\"online\"}"));
    httpServer.start();
  }

  @AfterEach
  void tearDown() {
    if (httpServer != null) {
      httpServer.stop(0);
    }
  }

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void syncRunsAndReturnDetail() throws Exception {
    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();
    NodeResponse node = nodeService.create(new CreateNodeRequest(
      "runs-node",
      "Run sync node",
      baseUrl,
      "secret-token",
      true,
      null
    ));

    nodeService.syncProfiles(node.id());
    runSyncService.syncRunsForNode(node.id());
    runSyncService.syncRunsForNode(node.id());

    String listJson = mockMvc.perform(get("/api/runs").param("nodeId", String.valueOf(node.id())))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.items.length()").value(1))
      .andReturn()
      .getResponse()
      .getContentAsString();

    JsonNode payload = objectMapper.readTree(listJson);
    long runId = payload.path("items").get(0).path("id").asLong();

    mockMvc.perform(get("/api/runs/{runId}", runId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.externalRunId").value("run-1"))
      .andExpect(jsonPath("$.timeline.length()").value(3))
      .andExpect(jsonPath("$.logs.length()").value(1))
      .andExpect(jsonPath("$.checkpoints.length()").value(1));
  }

  private void writeJson(com.sun.net.httpserver.HttpExchange exchange, String body) throws java.io.IOException {
    byte[] response = body.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json");
    exchange.sendResponseHeaders(200, response.length);
    try (OutputStream output = exchange.getResponseBody()) {
      output.write(response);
    }
  }
}
