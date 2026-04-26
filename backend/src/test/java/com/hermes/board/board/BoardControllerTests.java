package com.hermes.board.board;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hermes.board.board.domain.WorkItem;
import com.hermes.board.board.repository.WorkItemRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class BoardControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private WorkItemRepository workItemRepository;

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void boardReturnsColumns() throws Exception {
    mockMvc.perform(get("/api/board"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.columns").isArray());
  }

  @Test
  @WithMockUser(username = "operator", roles = "OPERATOR")
  void operatorCannotUpdateBoardItems() throws Exception {
    long workItemId = createWorkItem().getId();

    mockMvc.perform(patch("/api/board/work-items/{workItemId}", workItemId)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"status":"running","owner":"ops","priority":"high"}
        """))
      .andExpect(status().isForbidden());
  }

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void reviewerCanUpdateBoardItems() throws Exception {
    long workItemId = createWorkItem().getId();

    mockMvc.perform(patch("/api/board/work-items/{workItemId}", workItemId)
        .contentType(MediaType.APPLICATION_JSON)
        .content("""
          {"status":"done","owner":"reviewer","priority":"high"}
        """))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.status").value("done"))
      .andExpect(jsonPath("$.owner").value("reviewer"))
      .andExpect(jsonPath("$.priority").value("HIGH"));
  }

  private WorkItem createWorkItem() {
    WorkItem workItem = new WorkItem();
    workItem.setItemType("RUN");
    workItem.setTitle("Review me");
    workItem.setStatus("needs_review");
    workItem.setPriority("MEDIUM");
    workItem.setCreatedAt(LocalDateTime.now());
    workItem.setUpdatedAt(LocalDateTime.now());
    return workItemRepository.save(workItem);
  }
}
