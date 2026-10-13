package com.lak.moviebooking.reporting.application;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.common.application.error.ApplicationException;
public record ReportingCriteria(LocalDate from, LocalDate to, UUID cinemaId, UUID movieId, UUID voucherId,
                                Group groupBy, int page, int size, String sort) {
    public enum Group { DAY, MOVIE, CINEMA, SHOWTIME }
    public ReportingCriteria {
        if(from==null || to==null || to.isBefore(from) || ChronoUnit.DAYS.between(from,to)>365
                || from.getYear()<1 || to.getYear()>9999 || groupBy==null || page<0 || size<1 || size>100
                || sort==null || !Set.of("key,asc","key,desc").contains(sort)) invalid();
    }
    public boolean descending() { return sort.endsWith("desc"); }
    public ReportingCriteria withMovie(UUID movie) { return new ReportingCriteria(from,to,cinemaId,movie,voucherId,groupBy,page,size,sort); }
    public ReportingCriteria withCinema(UUID cinema) { return new ReportingCriteria(from,to,cinema,movieId,voucherId,groupBy,page,size,sort); }
    public static Group group(String value) { try { return Group.valueOf(value); } catch(IllegalArgumentException exception) { throw ApplicationException.businessRule("INVALID_REPORT_FILTER","Invalid report grouping"); } }
    private static void invalid() { throw ApplicationException.businessRule("INVALID_REPORT_FILTER","Reports require a valid period of at most 366 days, paging and key sort"); }
}
