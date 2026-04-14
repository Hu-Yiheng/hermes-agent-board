package com.hermes.board.run;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RunControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void listRunsReturnsOk() throws Exception {
    mockMvc.perform(get("/api/runs"))
      .andExpect(status().isOk());
  }
}
