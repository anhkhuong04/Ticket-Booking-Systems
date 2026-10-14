package com.lak.moviebooking.cinema.application;

import java.util.List;

public record CinemaStaffPage(List<CinemaStaffView> content,int page,int size,long totalElements,int totalPages) {
    public CinemaStaffPage {content=List.copyOf(content);}
}
