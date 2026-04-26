package com.hermes.board.connector;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFsHermesWriterTests {

  private final LocalFsHermesWriter writer = new LocalFsHermesWriter();

  @Test
  void updateMemoryEntryReplacesMatchingBlock(@TempDir Path home) throws Exception {
    Path memDir = home.resolve("memories");
    Files.createDirectories(memDir);
    Path file = memDir.resolve("MEMORY.md");
    Files.writeString(file,
      "First entry about Shanghai.\n§\nSecond entry about Weixin.\n",
      StandardCharsets.UTF_8);

    boolean ok = writer.updateMemoryEntry(home.toString(), "MEMORY",
      "First entry about Shanghai.", "First entry about Hong Kong.");
    assertThat(ok).isTrue();

    List<String> blocks = LocalFsHermesWriter.splitBlocks(Files.readString(file, StandardCharsets.UTF_8));
    assertThat(blocks).containsExactly(
      "First entry about Hong Kong.",
      "Second entry about Weixin."
    );
  }

  @Test
  void removeMemoryEntryDropsMatchingBlock(@TempDir Path home) throws Exception {
    Path memDir = home.resolve("memories");
    Files.createDirectories(memDir);
    Path file = memDir.resolve("USER.md");
    Files.writeString(file, "Keep this.\n§\nArchive this.\n§\nKeep that.\n", StandardCharsets.UTF_8);

    boolean ok = writer.removeMemoryEntry(home.toString(), "USER", "Archive this.");
    assertThat(ok).isTrue();

    List<String> blocks = LocalFsHermesWriter.splitBlocks(Files.readString(file, StandardCharsets.UTF_8));
    assertThat(blocks).containsExactly("Keep this.", "Keep that.");
  }

  @Test
  void updateAppendsWhenNoMatch(@TempDir Path home) throws Exception {
    Path memDir = home.resolve("memories");
    Files.createDirectories(memDir);
    Path file = memDir.resolve("MEMORY.md");
    Files.writeString(file, "Existing entry.\n", StandardCharsets.UTF_8);

    boolean ok = writer.updateMemoryEntry(home.toString(), "MEMORY",
      "Does not exist.", "Brand new memory entry.");
    assertThat(ok).isTrue();

    List<String> blocks = LocalFsHermesWriter.splitBlocks(Files.readString(file, StandardCharsets.UTF_8));
    assertThat(blocks).containsExactly("Existing entry.", "Brand new memory entry.");
  }
}
