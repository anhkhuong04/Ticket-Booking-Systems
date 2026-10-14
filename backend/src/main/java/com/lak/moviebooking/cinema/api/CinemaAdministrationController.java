package com.lak.moviebooking.cinema.api;

import java.util.List;
import java.util.UUID;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.cinema.application.AuditoriumView;
import com.lak.moviebooking.cinema.application.AuditoriumLayout;
import com.lak.moviebooking.cinema.application.CinemaBranchAdministration;
import com.lak.moviebooking.cinema.application.CinemaBranchView;
import com.lak.moviebooking.identity.application.BranchManagerCommand;
import com.lak.moviebooking.identity.application.BranchManagerView;
import com.lak.moviebooking.cinema.application.AuditoriumWriteCommand;
import com.lak.moviebooking.cinema.application.CinemaAdminView;
import com.lak.moviebooking.cinema.application.CinemaAdministration;
import com.lak.moviebooking.cinema.application.CinemaDetail;
import com.lak.moviebooking.cinema.application.CinemaWriteCommand;
import com.lak.moviebooking.cinema.application.SeatView;
import com.lak.moviebooking.cinema.application.SeatWriteCommand;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/admin")
public class CinemaAdministrationController {
    private final CinemaAdministration cinemaAdministration;
    private final CinemaScopeAuthorizer cinemaScopeAuthorizer;
    private final CinemaBranchAdministration branches;

    public CinemaAdministrationController(CinemaAdministration cinemaAdministration, CinemaScopeAuthorizer cinemaScopeAuthorizer,CinemaBranchAdministration branches) {
        this.cinemaAdministration = cinemaAdministration; this.cinemaScopeAuthorizer = cinemaScopeAuthorizer;this.branches=branches;
    }

    @GetMapping("/cinemas") public List<CinemaAdminView> cinemas(@AuthenticationPrincipal AuthenticatedPrincipal actor) {
        return cinemaAdministration.cinemas(actor.roles().contains("SUPER_ADMIN") ? null : cinemaScopeAuthorizer.accessibleCinemaIds(actor));
    }
    @PostMapping("/cinemas") public CinemaDetail createCinema(@AuthenticationPrincipal AuthenticatedPrincipal actor, @Valid @RequestBody CreateCinemaRequest request) {
        cinemaScopeAuthorizer.requireSuperAdmin(actor, "/api/admin/cinemas"); return branches.create(actor.userId(), request.cinema(),request.manager().command());
    }
    @PutMapping("/cinemas/{cinemaId}") public CinemaDetail updateCinema(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID cinemaId, @Valid @RequestBody CinemaRequest request) {
        cinemaScopeAuthorizer.requireAccess(actor, cinemaId); return branches.update(actor.userId(), cinemaId, request.toCommand());
    }
    @DeleteMapping("/cinemas/{cinemaId}") public void deactivateCinema(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID cinemaId) {
        cinemaScopeAuthorizer.requireAccess(actor, cinemaId); cinemaAdministration.deactivateCinema(actor.userId(), cinemaId);
    }
    @GetMapping("/cinemas/{cinemaId}/auditoriums") public List<AuditoriumView> auditoriums(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID cinemaId) {
        cinemaScopeAuthorizer.requireAccess(actor, cinemaId); return cinemaAdministration.auditoriums(cinemaId);
    }
    @GetMapping("/cinemas/{cinemaId}/branch") public CinemaBranchView branch(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID cinemaId) {
        cinemaScopeAuthorizer.requireAccess(actor,cinemaId);return branches.find(cinemaId);
    }
    @PostMapping("/cinemas/{cinemaId}/manager") public BranchManagerView manager(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID cinemaId,@Valid @RequestBody ManagerRequest request) {
        cinemaScopeAuthorizer.requireSuperAdmin(actor,"/api/admin/cinemas/"+cinemaId+"/manager");return branches.createManager(actor.userId(),cinemaId,request.command());
    }
    @GetMapping("/auditoriums/{auditoriumId}/layout") public AuditoriumLayout layout(@AuthenticationPrincipal AuthenticatedPrincipal actor,@PathVariable UUID auditoriumId) {
        cinemaScopeAuthorizer.requireAccess(actor,cinemaAdministration.auditorium(auditoriumId).cinemaId());return cinemaAdministration.layout(auditoriumId);
    }
    @PostMapping("/cinemas/{cinemaId}/auditoriums") public AuditoriumView createAuditorium(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID cinemaId, @Valid @RequestBody AuditoriumRequest request) {
        cinemaScopeAuthorizer.requireAccess(actor, cinemaId); return cinemaAdministration.createAuditorium(actor.userId(), cinemaId, request.toCommand());
    }
    @PutMapping("/auditoriums/{auditoriumId}") public AuditoriumView updateAuditorium(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID auditoriumId, @Valid @RequestBody AuditoriumRequest request) {
        AuditoriumView auditorium = cinemaAdministration.auditorium(auditoriumId); cinemaScopeAuthorizer.requireAccess(actor, auditorium.cinemaId()); return cinemaAdministration.updateAuditorium(actor.userId(), auditoriumId, request.toCommand());
    }
    @DeleteMapping("/auditoriums/{auditoriumId}") public void deactivateAuditorium(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID auditoriumId) {
        AuditoriumView auditorium = cinemaAdministration.auditorium(auditoriumId); cinemaScopeAuthorizer.requireAccess(actor, auditorium.cinemaId()); cinemaAdministration.deactivateAuditorium(actor.userId(), auditoriumId);
    }
    @GetMapping("/auditoriums/{auditoriumId}/seats") public List<SeatView> seats(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID auditoriumId) {
        AuditoriumView auditorium = cinemaAdministration.auditorium(auditoriumId); cinemaScopeAuthorizer.requireAccess(actor, auditorium.cinemaId()); return cinemaAdministration.seats(auditoriumId);
    }
    @PutMapping("/auditoriums/{auditoriumId}/seats") public List<SeatView> replaceSeats(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID auditoriumId, @Valid @RequestBody List<@Valid SeatRequest> seats) {
        AuditoriumView auditorium = cinemaAdministration.auditorium(auditoriumId); cinemaScopeAuthorizer.requireAccess(actor, auditorium.cinemaId()); return cinemaAdministration.replaceSeats(actor.userId(), auditoriumId, seats.stream().map(SeatRequest::toCommand).toList());
    }

    public record CinemaRequest(@NotBlank @Size(max=150) String name, @NotBlank @Size(max=500) String address, @NotBlank @Size(max=100) String city, @NotBlank String timezone, @NotNull @Pattern(regexp="ACTIVE|INACTIVE") String status) { CinemaWriteCommand toCommand(){return new CinemaWriteCommand(name,address,city,timezone,status);} }
    public record CreateCinemaRequest(@NotBlank @Size(max=150) String name,@NotBlank @Size(max=500) String address,@NotBlank @Size(max=100) String city,@NotBlank String timezone,@NotNull @Pattern(regexp="ACTIVE|INACTIVE") String status,@NotNull @Valid ManagerRequest manager) {
        CinemaWriteCommand cinema(){return new CinemaWriteCommand(name,address,city,timezone,status);}
    }
    public record ManagerRequest(@NotBlank @Size(max=150) String fullName,@NotBlank @Email @Size(max=320) String email,@NotBlank @Size(min=12,max=72) String password) {
        BranchManagerCommand command(){return new BranchManagerCommand(fullName,email,password);}
        @Override public String toString() { return "ManagerRequest[redacted]"; }
    }
    public record AuditoriumRequest(@NotBlank String name, @NotBlank String screenFormat, @Min(0) int cleanupMinutes, @Pattern(regexp="ACTIVE|INACTIVE") String status) { AuditoriumWriteCommand toCommand(){return new AuditoriumWriteCommand(name,screenFormat,cleanupMinutes,status);} }
    public record SeatRequest(@NotBlank String rowLabel, @Min(1) int seatNumber, @Pattern(regexp="STANDARD|VIP|COUPLE") String seatType, String pairKey, @Pattern(regexp="ACTIVE|LOCKED") String status) { SeatWriteCommand toCommand(){return new SeatWriteCommand(rowLabel,seatNumber,seatType,pairKey,status);} }
}
