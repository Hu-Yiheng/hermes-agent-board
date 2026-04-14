package com.hermes.board.connector;

import com.hermes.board.node.domain.Node;
import java.util.List;

public interface HermesConnector {

  boolean ping(Node node);

  List<String> fetchProfiles(Node node);
}
