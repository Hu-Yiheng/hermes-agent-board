package com.hermes.board.auth;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTests {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void loginReturnsAccessTokenAndRefreshCookie() throws Exception {
    mockMvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.accessToken").isString())
      .andExpect(jsonPath("$.user.username").value("admin"))
      .andExpect(jsonPath("$.user.role").value("ADMIN"))
      .andExpect(cookie().exists("hermes_refresh_token"));
  }

  @Test
  void invalidPasswordReturnsUnauthorized() throws Exception {
    mockMvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void meRequiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/auth/me"))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void refreshReturnsNewAccessToken() throws Exception {
    MvcResult login = mockMvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"admin\",\"password\":\"admin123\"}"))
      .andExpect(status().isOk())
      .andReturn();

    Cookie refreshCookie = login.getResponse().getCookie("hermes_refresh_token");

    mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.accessToken").isString())
      .andExpect(cookie().exists("hermes_refresh_token"));
  }

  @Test
  void meReturnsCurrentUserForAccessToken() throws Exception {
    MvcResult login = mockMvc.perform(post("/api/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"username\":\"reviewer\",\"password\":\"reviewer123\"}"))
      .andExpect(status().isOk())
      .andReturn();

    String token = login.getResponse().getContentAsString().replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");

    mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.username").value("reviewer"))
      .andExpect(jsonPath("$.role").value("REVIEWER"));
  }

  @Test
  @WithMockUser(username = "admin", roles = "ADMIN")
  void adminCanListUsers() throws Exception {
    mockMvc.perform(get("/api/users"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].username").exists())
      .andExpect(jsonPath("$[0].role").exists());
  }

  @Test
  @WithMockUser(username = "admin", roles = "ADMIN")
  void adminCanUpdateUserRole() throws Exception {
    mockMvc.perform(patch("/api/users/2/role")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"role\":\"REVIEWER\"}"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.username").value("operator"))
      .andExpect(jsonPath("$.role").value("REVIEWER"));
  }

  @Test
  @WithMockUser(username = "reviewer", roles = "REVIEWER")
  void nonAdminCannotManageUsers() throws Exception {
    mockMvc.perform(get("/api/users"))
      .andExpect(status().isForbidden());
  }
}
