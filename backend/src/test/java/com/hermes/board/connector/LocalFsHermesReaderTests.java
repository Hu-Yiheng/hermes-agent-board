package com.hermes.board.connector;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFsHermesReaderTests {

  private final LocalFsHermesReader reader = new LocalFsHermesReader();

  @Test
  void readsSessionsFromStateDb(@TempDir Path home) throws Exception {
    Path stateDb = home.resolve("state.db");
    String url = "jdbc:sqlite:" + stateDb.toAbsolutePath();
    try (Connection connection = DriverManager.getConnection(url);
         Statement statement = connection.createStatement()) {
      statement.execute("create table sessions (id text primary key, source text, model text, "
        + "billing_provider text, parent_session_id text, started_at real not null, ended_at real, "
        + "end_reason text, message_count int, tool_call_count int, input_tokens int, output_tokens int, "
        + "estimated_cost_usd real, actual_cost_usd real, title text)");
      statement.execute("insert into sessions values('cron_abc','cron','gpt-5.4','openai-codex',null,"
        + "1777078847.87,1777079866.04,'cron_complete',16,8,1000,200,0.0,null,'Daily Brief')");
      statement.execute("insert into sessions values('cli_def','cli','gpt-5.4','openai-codex',null,"
        + "1777079900.0,null,null,5,2,500,100,null,null,null)");
      statement.execute("insert into sessions values('cron_xyz','cron','gpt-5.4','openai-codex','cron_abc',"
        + "1776906034.10,1776906036.00,'error: timeout',2,1,200,50,null,null,null)");
    }

    List<HermesConnector.HermesRunSnapshot> sessions = reader.readSessions(home.toString());
    assertThat(sessions).hasSize(3);
    assertThat(sessions)
      .extracting(HermesConnector.HermesRunSnapshot::externalRunId)
      .containsExactly("cli_def", "cron_abc", "cron_xyz");
    assertThat(sessions.get(1).status()).isEqualTo("SUCCEEDED");
    assertThat(sessions.get(0).status()).isEqualTo("RUNNING");
    assertThat(sessions.get(2).status()).isEqualTo("FAILED");
    assertThat(sessions.get(1).model()).isEqualTo("gpt-5.4");
    assertThat(sessions.get(1).sourcePlatform()).isEqualTo("cron");
    assertThat(sessions.get(2).blockerReason()).contains("timeout");
  }

  @Test
  void readsMemoriesFromMarkdown(@TempDir Path home) throws Exception {
    Path memDir = home.resolve("memories");
    Files.createDirectories(memDir);
    Files.writeString(memDir.resolve("MEMORY.md"),
      "First memory line about Shanghai.\n§\nSecond memory entry about Weixin.\n",
      StandardCharsets.UTF_8);
    Files.writeString(memDir.resolve("USER.md"),
      "User prefers structured reports.\n", StandardCharsets.UTF_8);

    List<HermesConnector.HermesMemorySnapshot> entries = reader.readMemories(home.toString());
    assertThat(entries).hasSize(3);
    assertThat(entries)
      .extracting(HermesConnector.HermesMemorySnapshot::source)
      .containsOnly("MEMORY", "USER");
    assertThat(entries)
      .extracting(HermesConnector.HermesMemorySnapshot::content)
      .anyMatch(c -> c.contains("Shanghai"))
      .anyMatch(c -> c.contains("Weixin"))
      .anyMatch(c -> c.contains("structured reports"));
  }

  @Test
  void readsSkillsFromYamlFrontmatter(@TempDir Path home) throws Exception {
    Path skillsDir = home.resolve("skills/apple/apple-notes");
    Files.createDirectories(skillsDir);
    Files.writeString(skillsDir.resolve("SKILL.md"), """
      ---
      name: apple-notes
      description: Manage Apple Notes via the memo CLI on macOS.
      version: 2.1.0
      ---

      Body of the skill.
      """, StandardCharsets.UTF_8);

    Path researchDir = home.resolve("skills/research/arxiv");
    Files.createDirectories(researchDir);
    Files.writeString(researchDir.resolve("SKILL.md"), """
      ---
      name: arxiv
      description: "Search arXiv papers"
      version: 1
      ---
      """, StandardCharsets.UTF_8);

    List<HermesConnector.HermesSkillSnapshot> skills = reader.readSkills(home.toString());
    assertThat(skills).hasSize(2);
    assertThat(skills)
      .extracting(HermesConnector.HermesSkillSnapshot::name)
      .containsExactlyInAnyOrder("apple-notes", "arxiv");
    assertThat(skills)
      .filteredOn(s -> "apple-notes".equals(s.name()))
      .singleElement()
      .satisfies(skill -> {
        assertThat(skill.category()).isEqualTo("apple");
        assertThat(skill.description()).isEqualTo("Manage Apple Notes via the memo CLI on macOS.");
        assertThat(skill.version()).isEqualTo(2);
        assertThat(skill.enabled()).isTrue();
      });
  }
}
