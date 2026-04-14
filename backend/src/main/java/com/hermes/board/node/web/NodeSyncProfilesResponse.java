package com.hermes.board.node.web;

import java.util.List;

public record NodeSyncProfilesResponse(
  Long nodeId,
  int syncedProfiles,
  List<NodeProfileResponse> profiles
) {
}
