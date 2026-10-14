package com.lak.moviebooking.cinema.api;

import java.time.LocalDate;
import java.util.UUID;
import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.cinema.application.*;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/admin/cinemas/{cinemaId}/staff")
public class CinemaStaffController {
    private final CinemaStaffManagement staff;
    private final CinemaScopeAuthorizer scope;
    public CinemaStaffController(CinemaStaffManagement staff,CinemaScopeAuthorizer scope){this.staff=staff;this.scope=scope;}
    @GetMapping public CinemaStaffPage search(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID cinemaId,
            @RequestParam(required=false) @Size(max=150) String q,
            @RequestParam(required=false) @Pattern(regexp="ACTIVE|INACTIVE") String status,
            @RequestParam(required=false) @Pattern(regexp="BOX_OFFICE|TICKET_ATTENDANT|PROJECTIONIST|CUSTOMER_SERVICE") String position,
            @RequestParam(defaultValue="0") @Min(0) @Max(1000000) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        scope.requireAccess(actor,cinemaId);return staff.search(cinemaId,q,status,position,page,size);
    }
    @PostMapping public CinemaStaffView create(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID cinemaId,@Valid @RequestBody StaffRequest request) {
        scope.requireAccess(actor,cinemaId);return staff.create(actor.userId(),cinemaId,request.command());
    }
    @PutMapping("/{staffId}") public CinemaStaffView update(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID cinemaId,@PathVariable UUID staffId,@Valid @RequestBody StaffRequest request) {
        scope.requireAccess(actor,cinemaId);return staff.update(actor.userId(),cinemaId,staffId,request.command());
    }
    public record StaffRequest(@NotBlank @Pattern(regexp="[A-Za-z0-9][A-Za-z0-9-]{2,79}") String employeeCode,
                               @NotBlank @Size(max=150) String fullName,
                               @NotNull @Pattern(regexp="BOX_OFFICE|TICKET_ATTENDANT|PROJECTIONIST|CUSTOMER_SERVICE") String position,
                               @NotNull @Pattern(regexp="ACTIVE|INACTIVE") String status,@NotNull LocalDate joinedOn,@Min(0) long version) {
        CinemaStaffCommand command(){return new CinemaStaffCommand(employeeCode,fullName,position,status,joinedOn,version);}
        @Override public String toString() { return "StaffRequest[position="+position+",status="+status+",version="+version+"]"; }
    }
}
