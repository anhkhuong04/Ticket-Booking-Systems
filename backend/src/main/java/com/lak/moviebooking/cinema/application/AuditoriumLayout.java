package com.lak.moviebooking.cinema.application;

import java.util.List;

public record AuditoriumLayout(AuditoriumView room,List<SeatView> seats,boolean mutable) {
    public AuditoriumLayout {seats=List.copyOf(seats);}
}
