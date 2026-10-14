package com.lak.moviebooking.cinema.application;

import java.util.List;
import com.lak.moviebooking.identity.application.BranchManagerView;

public record CinemaBranchView(CinemaDetail cinema, List<AuditoriumView> auditoriums, long seatCount,
                               long activeStaff, long inactiveStaff, BranchManagerView manager) {
    public CinemaBranchView { auditoriums=List.copyOf(auditoriums); }
}
