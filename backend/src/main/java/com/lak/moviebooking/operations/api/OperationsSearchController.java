package com.lak.moviebooking.operations.api;

import java.time.LocalDate;
import java.util.UUID;
import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.operations.application.*;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/admin")
public class OperationsSearchController {
    private final OperationsSearch search;
    private final CinemaScopeAuthorizer scope;
    public OperationsSearchController(OperationsSearch search,CinemaScopeAuthorizer scope){this.search=search;this.scope=scope;}

    @GetMapping("/booking-details")
    public AdminBookingDetail detail(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam @NotBlank @Size(max=48) String bookingCode) {
        return search.detail(bookingCode, scope.accessibleCinemaIds(actor));
    }

    @GetMapping({"/bookings/search","/payments/search","/refunds/search","/users/search"})
    public OperationsPage<?> search(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            jakarta.servlet.http.HttpServletRequest request,
            @RequestParam(required=false) @Size(max=150) String q,
            @RequestParam(required=false) @Pattern(regexp="[A-Z_]{1,32}") String status,
            @RequestParam(required=false) @Pattern(regexp="PAYMENT_REVIEW|OVERDUE_PAYMENT|OVERDUE_REFUND|REFUND_FAILED|CANCELLED_SHOWTIME|PAID_WITHOUT_TICKET") String exception,
            @RequestParam(required=false) UUID cinemaId,@RequestParam(required=false) LocalDate date,
            @RequestParam(defaultValue="false") boolean overdue,
            @RequestParam(required=false) @Pattern(regexp="SUPER_ADMIN|CINEMA_MANAGER|CUSTOMER|TICKET_STAFF") String role,
            @RequestParam(defaultValue="0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        var filter=new OperationsCriteria(q,status,exception,cinemaId,date,overdue,role,page,size);
        if(request.getRequestURI().endsWith("/users/search")){scope.requireSuperAdmin(actor,"/api/admin/users/search");return search.users(filter);}
        if(cinemaId!=null)scope.requireAccess(actor,cinemaId);
        var allowed=scope.accessibleCinemaIds(actor);
        if(request.getRequestURI().endsWith("/bookings/search"))return search.bookings(filter,allowed);
        if(request.getRequestURI().endsWith("/payments/search"))return search.payments(filter,allowed);
        return search.refunds(filter,allowed);
    }
}
