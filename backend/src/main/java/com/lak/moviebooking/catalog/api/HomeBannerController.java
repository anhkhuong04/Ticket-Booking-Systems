package com.lak.moviebooking.catalog.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.catalog.application.HomeBanner;
import com.lak.moviebooking.catalog.application.HomeBannerCommand;
import com.lak.moviebooking.catalog.application.HomeBannerManagement;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HomeBannerController {
    private final HomeBannerManagement banners;
    private final CinemaScopeAuthorizer authorizer;

    public HomeBannerController(HomeBannerManagement banners, CinemaScopeAuthorizer authorizer) {
        this.banners = banners;
        this.authorizer = authorizer;
    }

    @GetMapping("/home/banners")
    public List<HomeBanner> publicBanners() { return banners.publicBanners(); }

    @GetMapping("/admin/banners")
    public List<HomeBanner> adminBanners(@AuthenticationPrincipal AuthenticatedPrincipal actor) {
        requireAdmin(actor);
        return banners.adminBanners();
    }

    @PostMapping("/admin/banners")
    public HomeBanner create(@AuthenticationPrincipal AuthenticatedPrincipal actor, @Valid @RequestBody BannerRequest request) {
        requireAdmin(actor);
        return banners.create(actor.userId(), request.toCommand());
    }

    @PutMapping("/admin/banners/{id}")
    public HomeBanner update(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id,
            @Valid @RequestBody BannerRequest request) {
        requireAdmin(actor);
        return banners.update(actor.userId(), id, request.version(), request.toCommand());
    }

    @DeleteMapping("/admin/banners/{id}")
    public void archive(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id) {
        requireAdmin(actor);
        banners.archive(actor.userId(), id);
    }

    @PutMapping("/admin/banners/order")
    public List<HomeBanner> reorder(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @Valid @RequestBody BannerOrderRequest request) {
        requireAdmin(actor);
        return banners.reorder(actor.userId(), request.orderedIds());
    }

    private void requireAdmin(AuthenticatedPrincipal actor) { authorizer.requireSuperAdmin(actor, "/api/admin/banners"); }

    public record BannerRequest(UUID movieId, @NotBlank @Size(max = 2048) String imageUrl,
            @Size(max = 255) String altText, @NotBlank String mediaType,
            @NotBlank String status, @Min(0) @Max(1000) int sortOrder, Instant startsAt, Instant endsAt,
            @Min(0) int version) {
        HomeBannerCommand toCommand() { return new HomeBannerCommand(movieId, imageUrl, altText, mediaType, status, sortOrder, startsAt, endsAt); }
    }

    public record BannerOrderRequest(@NotNull List<@NotNull UUID> orderedIds) { }
}
