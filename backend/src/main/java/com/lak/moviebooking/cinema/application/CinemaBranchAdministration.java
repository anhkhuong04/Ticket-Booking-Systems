package com.lak.moviebooking.cinema.application;

import java.util.UUID;
import com.lak.moviebooking.identity.application.BranchManagerCommand;
import com.lak.moviebooking.identity.application.BranchManagerView;

public interface CinemaBranchAdministration {
    CinemaBranchView find(UUID cinemaId);
    CinemaDetail create(UUID actorId, CinemaWriteCommand cinema, BranchManagerCommand manager);
    CinemaDetail update(UUID actorId, UUID cinemaId, CinemaWriteCommand cinema);
    BranchManagerView createManager(UUID actorId, UUID cinemaId, BranchManagerCommand manager);
}
