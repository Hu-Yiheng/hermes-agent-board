package com.hermes.board.connector;

import com.hermes.board.node.domain.NodeConnectorType;
import org.springframework.stereotype.Component;

@Component
public class HermesConnectorFactory {

  private final RestClientHermesConnector restClientHermesConnector;

  public HermesConnectorFactory(RestClientHermesConnector restClientHermesConnector) {
    this.restClientHermesConnector = restClientHermesConnector;
  }

  public HermesConnector create(NodeConnectorType connectorType) {
    return restClientHermesConnector;
  }
}
