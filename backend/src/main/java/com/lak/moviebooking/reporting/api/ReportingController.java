package com.lak.moviebooking.reporting.api;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.reporting.application.ReportSummary;
import com.lak.moviebooking.reporting.application.ReportingQuery;
import com.lak.moviebooking.reporting.application.ReportingCriteria;
import com.lak.moviebooking.reporting.application.ReportBreakdown;
import com.lak.moviebooking.reporting.application.VoucherReport;
import com.lak.moviebooking.reporting.application.ReportMovieOptions;
import com.lak.moviebooking.common.api.pagination.PageResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class ReportingController {
    private final ReportingQuery reports;
    private final CinemaScopeAuthorizer scope;

    public ReportingController(ReportingQuery reports, CinemaScopeAuthorizer scope) {
        this.reports = reports;
        this.scope = scope;
    }

    @GetMapping("/reports/summary")
    public ReportSummary summary(@AuthenticationPrincipal AuthenticatedPrincipal actor,
                                 @RequestParam LocalDate from, @RequestParam LocalDate to,
                                 @RequestParam(required = false) UUID cinemaId) {
        if (to.isBefore(from) || to.isAfter(from.plusDays(365))) {
            throw com.lak.moviebooking.common.application.error.ApplicationException.businessRule("INVALID_REPORT_FILTER","Invalid report date range");
        }
        if (cinemaId != null) scope.requireAccess(actor, cinemaId);
        boolean allCinemas = actor.roles().contains("SUPER_ADMIN");
        Set<UUID> cinemaScope = scope.accessibleCinemaIds(actor);
        return reports.summary(from, to, cinemaId, cinemaScope, allCinemas);
    }
    @GetMapping("/reports/breakdown")
    public ReportBreakdown breakdown(@AuthenticationPrincipal AuthenticatedPrincipal actor,@RequestParam LocalDate from,@RequestParam LocalDate to,
            @RequestParam(required=false) UUID cinemaId,@RequestParam(required=false) UUID movieId,@RequestParam(defaultValue="DAY") String groupBy,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="key,asc") String sort) {
        if(cinemaId!=null) scope.requireAccess(actor,cinemaId);
        return reports.breakdown(new ReportingCriteria(from,to,cinemaId,movieId,null,ReportingCriteria.group(groupBy),page,size,sort),scope.accessibleCinemaIds(actor),actor.roles().contains("SUPER_ADMIN"));
    }
    @GetMapping("/reports/vouchers")
    public VoucherReport vouchers(@AuthenticationPrincipal AuthenticatedPrincipal actor,@RequestParam LocalDate from,@RequestParam LocalDate to,
            @RequestParam(required=false) UUID cinemaId,@RequestParam(required=false) UUID movieId,@RequestParam(required=false) UUID voucherId,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(defaultValue="key,asc") String sort) {
        if(cinemaId!=null) scope.requireAccess(actor,cinemaId);
        return reports.vouchers(new ReportingCriteria(from,to,cinemaId,movieId,voucherId,ReportingCriteria.Group.DAY,page,size,sort),scope.accessibleCinemaIds(actor),actor.roles().contains("SUPER_ADMIN"));
    }
    @GetMapping("/reports/movies")
    public PageResponse<ReportMovieOptions.Movie> movies(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam(required=false) UUID cinemaId,@RequestParam(required=false) String q,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        if(cinemaId!=null) scope.requireAccess(actor,cinemaId);
        var result=reports.movies(cinemaId,q,page,size,scope.accessibleCinemaIds(actor),actor.roles().contains("SUPER_ADMIN"));
        return new PageResponse<>(result.content(),result.page(),result.size(),result.totalElements(),result.totalPages());
    }
}
