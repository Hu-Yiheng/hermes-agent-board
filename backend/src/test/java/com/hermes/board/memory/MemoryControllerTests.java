package com.hermes.board.memory;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hermes.board.memory.repository.MemoryEntryRepository;
import com.hermes.board.memory.service.MemorySyncService;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.node.repository.ProfileRepository;
import com.hermes.board.node.service.NodeService;
import com.hermes.board.node.web.CreateNodeRequest;
import com.hermes.board.node.web.NodeResponse;
import com.hermes.board.review.repository.ReviewItemRepository;
import com.hermes.board.run.repository.RunCheckpointRepository;
import com.hermes.board.run.repository.RunEventRepository;
import com.hermes.board.run.repository.RunRepository;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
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
class MemoryControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private NodeService nodeService;

  @Autowired
  private MemorySyncService memorySyncService;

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
  private ReviewItemRepository reviewItemRepository;

  @Autowired
  private MemoryEntryRepository memoryEntryRepository;

  @Autowired
  private ObjectMapper objectMapper;

  private HttpServer httpServer;
  private AtomicReference<String> memoryResponse;

  @BeforeEach
  void setUp() throws Exception {
    reviewItemRepository.deleteAll();
    memoryEntryRepository.deleteAll();
    runCheckpointRepository.deleteAll();
    runEventRepository.deleteAll();
    runRepository.deleteAll();
    profileRepository.deleteAll();
    nodeRepository.deleteAll();

    memoryResponse = new AtomicReference<>("[]");
    httpServer = HttpServer.create(new InetSocketAddress(0), 0);
    httpServer.createContext("/api/profiles", exchange -> writeJson(exchange, """
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """));
    httpServer.createContext("/api/profiles/default/memory", exchange -> writeJson(exchange, memoryResponse.get()));
    httpServer.createContext("/alt/custom/profiles", exchange -> writeJson(exchange, """
      [{"id":"default","name":"Default Profile","status":"ready"}]
      """));
    httpServer.createContext("/alt/custom/memory/default", exchange -> writeJson(exchange, memoryResponse.get()));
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
  void syncMemoryPersistsEntriesUpdatesExistingRowsAndProjectsConflicts() throws Exception {
    memoryResponse.set("""
      [
        {
          "id":"mem-1",
          "content":"Remember build cadence",
          "status":"ACTIVE",
          "source":"MEMORY",
          "createdAt":"2026-04-15T01:00:00Z",
          "updatedAt":"2026-04-15T01:00:00Z"
        },
        {
          "id":"mem-2",
          "content":"Deployment window conflict",
          "status":"CONFLICT",
          "source":"MEMORY",
          "createdAt":"2026-04-15T01:05:00Z",
          "updatedAt":"2026-04-15T01:05:00Z"
        }
      ]
      """);

    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort();
    NodeResponse node = nodeService.create(new CreateNodeRequest(
      "memory-node",
      "Memory sync node",
      baseUrl,
      "secret-token",
      true,
      null,
      null
    ));

    nodeService.syncProfiles(node.id());
    memorySyncService.syncMemoryForNode(node.id());

    memoryResponse.set("""
      [
        {
          "id":"mem-1",
          "content":"Remember build cadence weekly",
          "status":"ACTIVE",
          "source":"MEMORY",
          "createdAt":"2026-04-15T01:00:00Z",
          "updatedAt":"2026-04-15T01:10:00Z"
        },
        {
          "id":"mem-2",
          "content":"Deployment window conflict",
          "status":"CONFLICT",
          "source":"MEMORY",
          "createdAt":"2026-04-15T01:05:00Z",
          "updatedAt":"2026-04-15T01:05:00Z"
        },
        {
          "id":"mem-3",
          "content":"Keep staging warm",
          "status":"ACTIVE",
          "source":"MEMORY",
          "createdAt":"2026-04-15T01:15:00Z",
          "updatedAt":"2026-04-15T01:15:00Z"
        }
      ]
      """);

    memorySyncService.syncMemoryForNode(node.id());

    mockMvc.perform(get("/api/memory"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.length()").value(3))
      .andExpect(jsonPath("$[?(@.content == 'Remember build cadence weekly')].source").value("MEMORY"));

    mockMvc.perform(get("/api/review"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[?(@.reviewType == 'MEMORY_CONFLICT')].linkedMemoryId").isNotEmpty());
  }

  @Test
  @WithMockUser(username = "admin", roles = "ADMIN")
  void connectorConfigOverridesMemoryEndpointPaths() throws Exception {
    memoryResponse.set("""
      [
        {
          "id":"mem-custom",
          "content":"Custom endpoint memory",
          "status":"ACTIVE",
          "source":"MEMORY",
          "createdAt":"2026-04-15T02:00:00Z",
          "updatedAt":"2026-04-15T02:00:00Z"
        }
      ]
      """);

    String baseUrl = "http://127.0.0.1:" + httpServer.getAddress().getPort() + "/alt";
    String connectorConfig = """
      {"profilePaths":["/custom/profiles"],"profileMemoryPaths":["/custom/memory/%s"]}
      """.trim().replace("\"", "\\\"");

    String createJson = mockMvc.perform(post("/api/nodes")
        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
        .content("""
          {
            "name":"memory-custom-node",
            "description":"Custom memory paths",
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
    memorySyncService.syncMemoryForNode(nodeId);

    mockMvc.perform(get("/api/memory"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[?(@.content == 'Custom endpoint memory')].source").value("MEMORY"));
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
