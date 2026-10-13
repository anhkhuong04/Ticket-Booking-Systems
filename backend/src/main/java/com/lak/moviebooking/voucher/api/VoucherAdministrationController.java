package com.lak.moviebooking.voucher.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.api.pagination.PageResponse;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.voucher.application.VoucherAdminView;
import com.lak.moviebooking.voucher.application.VoucherAdministration;
import com.lak.moviebooking.voucher.application.VoucherSearchCriteria;
import com.lak.moviebooking.voucher.application.VoucherSearchResult;
import com.lak.moviebooking.voucher.application.VoucherWriteCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/admin/vouchers")
public class VoucherAdministrationController {
    private final VoucherAdministration vouchers;
    private final CinemaScopeAuthorizer authorizer;

    public VoucherAdministrationController(VoucherAdministration vouchers, CinemaScopeAuthorizer authorizer) {
        this.vouchers = vouchers;
        this.authorizer = authorizer;
    }

    @GetMapping
    public PageResponse<VoucherAdminView> search(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam(required = false) String q, @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        authorizer.requireSuperAdmin(actor, "/api/admin/vouchers");
        VoucherSearchResult result = vouchers.search(new VoucherSearchCriteria(q, status, from, to, page, size, sort));
        return new PageResponse<>(result.content(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @GetMapping("/{id}")
    public VoucherAdminView find(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id) {
        authorizer.requireSuperAdmin(actor, "/api/admin/vouchers/" + id);
        return vouchers.find(id);
    }

    @PostMapping
    public VoucherAdminView create(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @Valid @RequestBody VoucherRequest request) {
        authorizer.requireSuperAdmin(actor, "/api/admin/vouchers");
        return vouchers.create(actor.userId(), request.toCommand());
    }

    @PutMapping("/{id}")
    public VoucherAdminView update(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id,
            @Valid @RequestBody VoucherRequest request) {
        authorizer.requireSuperAdmin(actor, "/api/admin/vouchers/" + id);
        return vouchers.update(actor.userId(), id, request.toCommand());
    }

    @PutMapping("/{id}/status")
    public VoucherAdminView setStatus(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request) {
        authorizer.requireSuperAdmin(actor, "/api/admin/vouchers/" + id + "/status");
        return vouchers.setStatus(actor.userId(), id, request.version(), request.status());
    }

    public record VoucherRequest(@NotBlank @Size(max = 64) String code,
            @NotBlank String discountType, @NotNull Long discountValue,
            @NotNull Long minOrderAmount, Long maxDiscountAmount, Instant startsAt, Instant endsAt,
            Integer usageLimit, Integer perUserLimit, @NotBlank String status,
            @Size(max = 50) List<@NotNull UUID> movieIds,
            @Size(max = 50) List<@NotNull UUID> cinemaIds, Long version) {
        VoucherWriteCommand toCommand() {
            return new VoucherWriteCommand(code, discountType, discountValue, minOrderAmount,
                    maxDiscountAmount, startsAt, endsAt, usageLimit, perUserLimit, status,
                    movieIds == null ? List.of() : movieIds, cinemaIds == null ? List.of() : cinemaIds, version);
        }
    }

    public record StatusRequest(@NotNull @Min(0) Long version, @NotBlank String status) { }
}
