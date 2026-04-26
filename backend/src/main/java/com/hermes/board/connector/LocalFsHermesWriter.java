package com.hermes.board.connector;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Mirror of LocalFsHermesReader: writes memory edits back into the
 * Hermes home directory so changes made through the dashboard persist.
 */
@Component
public class LocalFsHermesWriter {

  private static final Logger log = LoggerFactory.getLogger(LocalFsHermesWriter.class);

  public boolean updateMemoryEntry(String home, String source, String oldContent, String newContent) {
    Path file = memoryFile(home, source);
    if (file == null) {
      return false;
    }
    return rewrite(file, blocks -> {
      List<String> updated = new ArrayList<>(blocks.size());
      boolean replaced = false;
      for (String block : blocks) {
        if (!replaced && block.strip().equals(oldContent.strip())) {
          updated.add(newContent.strip());
          replaced = true;
        } else {
          updated.add(block);
        }
      }
      if (!replaced) {
        updated.add(newContent.strip());
      }
      return updated;
    });
  }

  public boolean removeMemoryEntry(String home, String source, String oldContent) {
    Path file = memoryFile(home, source);
    if (file == null) {
      return false;
    }
    return rewrite(file, blocks -> {
      List<String> updated = new ArrayList<>(blocks.size());
      boolean removed = false;
      for (String block : blocks) {
        if (!removed && block.strip().equals(oldContent.strip())) {
          removed = true;
          continue;
        }
        updated.add(block);
      }
      return updated;
    });
  }

  private Path memoryFile(String home, String source) {
    if (home == null || home.isBlank() || source == null || source.isBlank()) {
      return null;
    }
    String filename = source.toUpperCase() + ".md";
    Path memoryDir = Path.of(home, "memories");
    if (!Files.isDirectory(memoryDir)) {
      log.warn("Memory dir missing under {}; skipping write", home);
      return null;
    }
    return memoryDir.resolve(filename);
  }

  private boolean rewrite(Path file, java.util.function.Function<List<String>, List<String>> mutator) {
    try {
      List<String> blocks;
      if (Files.isRegularFile(file)) {
        String body = Files.readString(file, StandardCharsets.UTF_8);
        blocks = splitBlocks(body);
      } else {
        blocks = new ArrayList<>();
      }
      List<String> updated = mutator.apply(blocks);
      String serialised = String.join("\n§\n", updated);
      if (!serialised.endsWith("\n")) {
        serialised = serialised + "\n";
      }
      Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
      Files.writeString(tmp, serialised, StandardCharsets.UTF_8);
      Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      return true;
    } catch (IOException exception) {
      log.warn("Failed rewriting {}: {}", file, exception.getMessage());
      return false;
    }
  }

  static List<String> splitBlocks(String body) {
    List<String> blocks = new ArrayList<>();
    if (body == null) {
      return blocks;
    }
    String[] chunks = body.split("(?m)^§\\s*$");
    for (String chunk : chunks) {
      String trimmed = chunk.strip();
      if (!trimmed.isEmpty()) {
        blocks.add(trimmed);
      }
    }
    return blocks;
  }
}
