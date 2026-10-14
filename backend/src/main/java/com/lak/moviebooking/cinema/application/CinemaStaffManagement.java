package com.lak.moviebooking.cinema.application;

import java.util.UUID;

public interface CinemaStaffManagement {
    CinemaStaffPage search(UUID cinemaId,String q,String status,String position,int page,int size);
    CinemaStaffView create(UUID actorId,UUID cinemaId,CinemaStaffCommand command);
    CinemaStaffView update(UUID actorId,UUID cinemaId,UUID staffId,CinemaStaffCommand command);
}
