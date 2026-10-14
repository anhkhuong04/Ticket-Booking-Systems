package com.lak.moviebooking.cinema.application;

import java.time.LocalDate;

public record CinemaStaffCommand(String employeeCode,String fullName,String position,String status,LocalDate joinedOn,long version) { }
