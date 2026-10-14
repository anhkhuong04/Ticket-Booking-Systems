package com.lak.moviebooking.cinema.application;

import java.time.LocalDate;
import java.util.UUID;

public record CinemaStaffView(UUID id,UUID cinemaId,String employeeCode,String fullName,String position,
                             String status,LocalDate joinedOn,long version) { }
