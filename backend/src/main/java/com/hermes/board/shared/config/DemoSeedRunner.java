package com.hermes.board.shared.config;

import com.hermes.board.node.domain.Node;
import com.hermes.board.node.domain.NodeConnectorType;
import com.hermes.board.node.domain.NodeStatus;
import com.hermes.board.node.repository.NodeRepository;
import com.hermes.board.shared.security.SecretCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Seeds a single sample node when the demo profile boots so first-time
 * users see something on the dashboard without manual configuration.
 */
@Profile("demo")
@Component
public class DemoSeedRunner implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(DemoSeedRunner.class);
  private static final String DEFAULT_HERMES_HOME = System.getProperty("user.home") + "/.hermes";

  private final NodeRepository nodeRepository;
  private final SecretCipher secretCipher;

  public DemoSeedRunner(NodeRepository nodeRepository, SecretCipher secretCipher) {
    this.nodeRepository = nodeRepository;
    this.secretCipher = secretCipher;
  }

  @Override
  public void run(String... args) {
    if (nodeRepository.count() > 0) {
      return;
    }
    Node node = new Node();
    node.setName("local-hermes");
    node.setDescription("Sample node pointing at the local Hermes Agent (HTTP + filesystem). Edit base URL / token / localFsHome to match your install.");
    node.setBaseUrl("http://127.0.0.1:8642");
    node.setAccessToken(secretCipher.encrypt("hermes-local-dev-key"));
    node.setEnabled(false);
    node.setStatus(NodeStatus.UNKNOWN);
    node.setConnectorType(NodeConnectorType.HERMES_DASHBOARD);
    node.setConnectorConfig("{\"localFsHome\":\"" + DEFAULT_HERMES_HOME + "\"}");
    nodeRepository.save(node);
    log.info("Seeded demo Hermes node pointing at {} (disabled by default)", node.getBaseUrl());
  }
}
