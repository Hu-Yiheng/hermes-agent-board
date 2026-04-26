package com.hermes.board.analytics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OverviewControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void overviewReturnsHealthPayload() throws Exception {
    mockMvc.perform(get("/api/overview"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.runningRuns").exists())
      .andExpect(jsonPath("$.blockedRuns").exists())
      .andExpect(jsonPath("$.gatewayStatus").exists())
      .andExpect(jsonPath("$.profileHealth").isArray())
      .andExpect(jsonPath("$.recentIncidents").isArray())
      .andExpect(jsonPath("$.costTrend").isArray());
  }
}
