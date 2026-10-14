package com.lak.moviebooking.identity.application;

import java.util.Optional;
import java.util.UUID;

public interface BranchManagers {
    Optional<BranchManagerView> find(UUID cinemaId);
    BranchManagerView create(UUID actorId, UUID cinemaId, BranchManagerCommand command);
}
