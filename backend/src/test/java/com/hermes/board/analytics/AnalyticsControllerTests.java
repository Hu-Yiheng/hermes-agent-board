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
class AnalyticsControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void analyticsReturnsBreakdownPayload() throws Exception {
    mockMvc.perform(get("/api/analytics"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.summary").exists())
      .andExpect(jsonPath("$.daily").isArray())
      .andExpect(jsonPath("$.profiles").isArray())
      .andExpect(jsonPath("$.errorCategories").isArray());
  }
}
