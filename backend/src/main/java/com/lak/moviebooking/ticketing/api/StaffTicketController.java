package com.lak.moviebooking.ticketing.api;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.api.pagination.PageResponse;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.ticketing.application.StaffScanHistory;
import com.lak.moviebooking.ticketing.application.TicketQuery;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/staff")
class StaffTicketController {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private final TicketQuery tickets;
    private final StaffScanHistory scans;
    private final CinemaScopeAuthorizer scope;
    private final Clock clock;

    StaffTicketController(TicketQuery tickets, StaffScanHistory scans, CinemaScopeAuthorizer scope, Clock clock) {
        this.tickets = tickets;
        this.scans = scans;
        this.scope = scope;
        this.clock = clock;
    }

    @PostMapping("/tickets/lookup")
    LookupResponse lookup(@AuthenticationPrincipal AuthenticatedPrincipal staff, @Valid @RequestBody LookupRequest request) {
        var lookup = tickets.findByTicketOrBookingCode(request.code());
        scope.requireAccess(staff, lookup.cinemaId());
        var ticket = lookup.ticket();
        return new LookupResponse(ticket.ticketCode(), ticket.bookingCode(), ticket.movieTitle(), ticket.startAt(),
                ticket.auditoriumName(), ticket.cinemaName(), ticket.seatLabels(), ticket.status(), lookup.scannable());
    }

    @GetMapping("/scans")
    PageResponse<StaffScanHistory.Entry> scans(@AuthenticationPrincipal AuthenticatedPrincipal staff,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        LocalDate today = LocalDate.now(clock.withZone(VIETNAM));
        LocalDate start = from == null ? (to == null ? today : to) : from;
        LocalDate end = to == null ? start : to;
        if (end.isBefore(start) || start.getYear() < 1 || end.getYear() > 9999) {
            throw ApplicationException.businessRule("SCAN_DATE_RANGE_INVALID", "Scan date range is invalid");
        }
        var history = scans.search(scope.accessibleCinemaIds(staff), start.atStartOfDay(VIETNAM).toInstant(),
                end.plusDays(1).atStartOfDay(VIETNAM).toInstant(), page, size);
        return new PageResponse<>(history.content(), page, size, history.totalElements(),
                Math.toIntExact(Math.ceilDiv(history.totalElements(), size)));
    }

    record LookupRequest(@NotBlank @Size(max = 80) String code) {}

    record LookupResponse(String ticketCode, String bookingCode, String movieTitle, Instant startAt,
                          String auditoriumName, String cinemaName, List<String> seatLabels, String status,
                          boolean scannable) {}
}
