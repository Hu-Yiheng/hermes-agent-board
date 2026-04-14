package com.hermes.board.connector;

import com.hermes.board.node.domain.Node;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class HermesConnectorFactory {

  public HermesConnector create(Node node) {
    return new StubHermesConnector();
  }

  private static class StubHermesConnector implements HermesConnector {
    @Override
    public boolean ping(Node node) {
      return node.getBaseUrl().startsWith("http");
    }

    @Override
    public List<String> fetchProfiles(Node node) {
      return List.of();
    }
  }
}
