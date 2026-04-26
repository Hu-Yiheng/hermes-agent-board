package com.hermes.board.run;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.node.service.NodeService;
import com.hermes.board.node.web.CreateNodeRequest;
import com.hermes.board.node.web.NodeResponse;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunEventRepository;
import com.hermes.board.run.repository.RunRepository;
import com.hermes.board.run.service.RunSyncService;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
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

  @Autowired
  private NodeRepository nodeRepository;

  @Autowired
  private ProfileRepository profileRepository;

  @Autowired
  private RunRepository runRepository;

  @Autowired
  private RunEventRepository runEventRepository;

  @Autowired
  private RunCheckpointRepository runCheckpointRepository;

  @Autowired
  private MemoryEntryRepository memoryEntryRepository;

  private HttpServer httpServer;
  private AtomicReference<String> profileResponse;
  private AtomicReference<String> runDetailResponse;
  private AtomicReference<String> runLogsResponse;
  private AtomicReference<String> runCheckpointResponse;
  private Queue<String> runResponses;

  @BeforeEach
  void setUp() throws Exception {
    memoryEntryRepository.deleteAll();
    runCheckpointRepository.deleteAll();
    runEventRepository.deleteAll();
    runRepository.deleteAll();
    profileRepository.deleteAll();
    nodeRepository.deleteAll();

    profileResponse = new AtomicReference<>("[]");
    runDetailResponse = new AtomicReference<>("{}");
    runLogsResponse = new AtomicReference<>("[]");
    runCheckpointResponse = new AtomicReference<>("[]");
    runResponses = new ArrayDeque<>();

    httpServer = HttpServer.create(new InetSocketAddress(0), 0);
    httpServer.createContext("/api/profiles", exchange -> writeJson(exchange, profileResponse.get()));
    httpServer.createContext("/api/runs", exchange -> writeJson(exchange, runResponses.isEmpty() ? "[]" : runResponses.remove()));
    httpServer.createContext("/api/runs/run-1", exchange -> writeJson(exchange, runDetailResponse.get()));
    httpServer.createContext("/api/runs/run-1/logs", exchange -> writeJson(exchange, runLogsResponse.get()));
    httpServer.createContext("/api/runs/run-1/checkpoints", exchange -> writeJson(exchange, runCheckpointResponse.get()));
    httpServer.createContext("/alt/custom/profiles", exchange -> writeJson(exchange, """
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """));
    httpServer.createContext("/alt/custom/runs", exchange -> writeJson(exchange, """
      [{
        "id":"run-1",
        "title":"Custom Run",
        "status":"SUCCEEDED",
        "profileKey":"default",
        "startedAt":"2026-04-14T07:00:00Z",
        "finishedAt":"2026-04-14T07:05:00Z",
        "updatedAt":"2026-04-14T07:05:00Z"
      }]
      """));
    httpServer.createContext("/alt/custom/runs/run-1", exchange -> writeJson(exchange, """
      {
        "id":"run-1",
        "title":"Custom Run",
        "status":"SUCCEEDED",
        "timeline":[
          {"timestamp":"2026-04-14T07:00:00Z","category":"system","message":"started"}
        ]
      }
      """));
    httpServer.createContext("/alt/custom/runs/run-1/logs", exchange -> writeJson(exchange, """
      [{"timestamp":"2026-04-14T07:01:00Z","level":"INFO","message":"custom log"}]
      """));
    httpServer.createContext("/alt/custom/runs/run-1/checkpoints", exchange -> writeJson(exchange, """
      [{"id":"cp-custom","createdAt":"2026-04-14T07:02:00Z","summary":"custom checkpoint"}]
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
    profileResponse.set("""
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """);
    runResponses.add("""
      [{
        "id":"run-1",
        "title":"Demo Run",
        "status":"SUCCEEDED",
        "profileKey":"default",
        "startedAt":"2026-04-14T07:00:00Z",
        "finishedAt":"2026-04-14T07:05:00Z",
        "updatedAt":"2026-04-14T07:05:00Z"
      }]
      """);
    runResponses.add("""
      [{
        "id":"run-1",
        "title":"Demo Run",
        "status":"SUCCEEDED",
        "profileKey":"default",
        "startedAt":"2026-04-14T07:00:00Z",
        "finishedAt":"2026-04-14T07:05:00Z",
        "updatedAt":"2026-04-14T07:05:00Z"
      }]
      """);
    runDetailResponse.set("""
      {
        "id":"run-1",
        "title":"Demo Run",
        "status":"SUCCEEDED",
        "timeline":[
          {"timestamp":"2026-04-14T07:00:00Z","category":"system","message":"started"},
          {"timestamp":"2026-04-14T07:05:00Z","category":"system","message":"completed"}
        ]
      }
      """);
    runLogsResponse.set("""
      [{"timestamp":"2026-04-14T07:01:00Z","level":"INFO","message":"step 1"}]
      """);
    runCheckpointResponse.set("""
      [{"id":"cp-1","createdAt":"2026-04-14T07:02:00Z","summary":"checkpoint saved"}]
      """);

    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();
    NodeResponse node = nodeService.create(new CreateNodeRequest(
      "runs-node",
      "Run sync node",
      baseUrl,
      "secret-token",
      true,
      null,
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

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void syncRunsMapsEachRunToItsMatchingProfile() throws Exception {
    profileResponse.set("""
      [
        {"id":"default","name":"Default Profile","status":"ready"},
        {"id":"ops","name":"Ops Profile","status":"ready"}
      ]
      """);
    runResponses.add("""
      [
        {
          "id":"run-1",
          "title":"Default Run",
          "status":"SUCCEEDED",
          "profileKey":"default",
          "startedAt":"2026-04-14T07:00:00Z",
          "finishedAt":"2026-04-14T07:05:00Z",
          "updatedAt":"2026-04-14T07:05:00Z"
        },
        {
          "id":"run-2",
          "title":"Ops Run",
          "status":"RUNNING",
          "profileKey":"ops",
          "startedAt":"2026-04-14T07:10:00Z",
          "updatedAt":"2026-04-14T07:10:00Z"
        }
      ]
      """);

    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();
    NodeResponse node = nodeService.create(new CreateNodeRequest(
      "runs-node-mapping",
      "Run mapping node",
      baseUrl,
      "secret-token",
      true,
      null,
      null
    ));

    nodeService.syncProfiles(node.id());
    runSyncService.syncRunsForNode(node.id());

    mockMvc.perform(get("/api/runs").param("nodeId", String.valueOf(node.id())))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.items.length()").value(2))
      .andExpect(jsonPath("$.items[?(@.externalRunId == 'run-1')].profileName").value("Default Profile"))
      .andExpect(jsonPath("$.items[?(@.externalRunId == 'run-2')].profileName").value("Ops Profile"));
  }

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void syncRunsUsesRemoteUpdatedAtCursorInsteadOfWallClockTime() throws Exception {
    profileResponse.set("""
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """);
    runResponses.add("""
      [
        {
          "id":"run-1",
          "title":"First Run",
          "status":"SUCCEEDED",
          "profileKey":"default",
          "startedAt":"2026-04-15T00:00:00Z",
          "finishedAt":"2026-04-15T00:00:02Z",
          "updatedAt":"2026-04-15T00:00:02Z"
        }
      ]
      """);
    runResponses.add("""
      [
        {
          "id":"run-1",
          "title":"First Run",
          "status":"SUCCEEDED",
          "profileKey":"default",
          "startedAt":"2026-04-15T00:00:00Z",
          "finishedAt":"2026-04-15T00:00:02Z",
          "updatedAt":"2026-04-15T00:00:02Z"
        },
        {
          "id":"run-2",
          "title":"Second Run",
          "status":"RUNNING",
          "profileKey":"default",
          "startedAt":"2026-04-15T00:00:05Z",
          "updatedAt":"2026-04-15T00:00:05Z"
        }
      ]
      """);

    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();
    NodeResponse node = nodeService.create(new CreateNodeRequest(
      "runs-node-cursor",
      "Run cursor node",
      baseUrl,
      "secret-token",
      true,
      null,
      null
    ));

    nodeService.syncProfiles(node.id());
    runSyncService.syncRunsForNode(node.id());
    runSyncService.syncRunsForNode(node.id());

    mockMvc.perform(get("/api/runs").param("nodeId", String.valueOf(node.id())))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.items.length()").value(2))
      .andExpect(jsonPath("$.items[?(@.externalRunId == 'run-2')].title").value("Second Run"));
  }

  @Test
  @WithMockUser(username = "admin", roles = "ADMIN")
  void connectorConfigOverridesRunEndpointPaths() throws Exception {
    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/alt";
    String connectorConfig = """
      {"profilePaths":["/custom/profiles"],"runsPaths":["/custom/runs"],"runDetailPaths":["/custom/runs/%s"],"runLogsPaths":["/custom/runs/%s/logs"],"runCheckpointPaths":["/custom/runs/%s/checkpoints"]}
      """.trim().replace("\"", "\\\"");

    String createJson = mockMvc.perform(post("/api/nodes")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {
            "name":"custom-run-node",
            "description":"Custom run paths",
            "baseUrl":"%s",
            "accessToken":"secret-token",
            "enabled":true,
            "connectorType":"HERMES_DASHBOARD",
            "connectorConfig":"%s"
          }
        """.formatted(baseUrl, connectorConfig)))
      .andExpect(status().isCreated())
      .andReturn()
      .getResponse()
      .getContentAsString();

    long nodeId = objectMapper.readTree(createJson).path("id").asLong();

    nodeService.syncProfiles(nodeId);
    runSyncService.syncRunsForNode(nodeId);

    String listJson = mockMvc.perform(get("/api/runs").param("nodeId", String.valueOf(nodeId)))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.items.length()").value(1))
      .andExpect(jsonPath("$.items[0].title").value("Custom Run"))
      .andReturn()
      .getResponse()
      .getContentAsString();

    long runId = objectMapper.readTree(listJson).path("items").get(0).path("id").asLong();

    mockMvc.perform(get("/api/runs/{runId}", runId))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.logs[0].message").value("custom log"))
      .andExpect(jsonPath("$.checkpoints[0].checkpointId").value("cp-custom"));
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
