package com.lak.moviebooking.catalog.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.lak.moviebooking.catalog.application.CatalogAdministration;
import com.lak.moviebooking.catalog.application.HomeBannerCommand;
import com.lak.moviebooking.catalog.application.HomeBannerManagement;
import com.lak.moviebooking.catalog.application.MovieWriteCommand;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.media.cloudinary.cloud-name=demo-cloud")
class HomeBannerManagementIT extends AbstractIntegrationTest {
    private static final String IMAGE = "https://res.cloudinary.com/demo-cloud/image/upload/v123/lak-movies/banner.webp";
    @Autowired private CatalogAdministration movies;
    @Autowired private HomeBannerManagement banners;

    @Test
    void publishesOnlyWithinScheduleAndRejectsStaleEdits() {
        UUID actor = UUID.randomUUID();
        UUID movie = movie(actor, "Banner movie", null);
        var draft = banners.create(actor, new HomeBannerCommand(movie, IMAGE, null, "IMAGE", "DRAFT", 0, null, null));
        assertThat(banners.publicBanners()).noneMatch(row -> row.id().equals(draft.id()));

        var published = banners.update(actor, draft.id(), draft.version(),
                new HomeBannerCommand(movie, IMAGE, null, "IMAGE", "PUBLISHED", 0, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600)));
        assertThat(banners.publicBanners()).anyMatch(row -> row.id().equals(published.id()));
        assertThatThrownBy(() -> banners.update(actor, draft.id(), draft.version(),
                new HomeBannerCommand(movie, IMAGE, null, "IMAGE", "DRAFT", 0, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting(error -> ((ApplicationException) error).code()).isEqualTo("BANNER_VERSION_CONFLICT");

        banners.archive(actor, draft.id());
        assertThat(banners.publicBanners()).noneMatch(row -> row.id().equals(draft.id()));
    }

    @Test
    void requiresTrailerForPublishedVideoAndReorders() {
        UUID actor = UUID.randomUUID();
        UUID movie = movie(actor, "No trailer", null);
        assertThatThrownBy(() -> banners.create(actor, new HomeBannerCommand(movie, IMAGE, null, "VIDEO", "PUBLISHED", 0, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting(error -> ((ApplicationException) error).code()).isEqualTo("BANNER_TRAILER_REQUIRED");
        var first = banners.create(actor, new HomeBannerCommand(movie, IMAGE, null, "IMAGE", "DRAFT", 0, null, null));
        var second = banners.create(actor, new HomeBannerCommand(movie, IMAGE, null, "IMAGE", "DRAFT", 1, null, null));
        var ids = banners.adminBanners().stream().map(row -> row.id()).toList();
        var reversed = new java.util.ArrayList<>(ids);
        java.util.Collections.reverse(reversed);
        assertThat(banners.reorder(actor, reversed).stream().map(row -> row.id())).containsExactlyElementsOf(reversed);
        assertThatThrownBy(() -> banners.reorder(actor, List.of(first.id())))
                .isInstanceOf(ApplicationException.class);
    }

    @Test
    void publishesStandalonePromotionWithoutMovieAndRequiresAccessibleText() {
        UUID actor = UUID.randomUUID();
        assertThatThrownBy(() -> banners.create(actor,
                new HomeBannerCommand(null, IMAGE, null, "IMAGE", "PUBLISHED", 0, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting(error -> ((ApplicationException) error).code()).isEqualTo("BANNER_INVALID");
        assertThatThrownBy(() -> banners.create(actor,
                new HomeBannerCommand(null, IMAGE, "Promotion", "VIDEO", "PUBLISHED", 0, null, null)))
                .isInstanceOf(ApplicationException.class)
                .extracting(error -> ((ApplicationException) error).code()).isEqualTo("BANNER_INVALID");

        var promotion = banners.create(actor,
                new HomeBannerCommand(null, IMAGE, "Ưu đãi cuối tuần", "IMAGE", "PUBLISHED", 0, null, null));
        assertThat(promotion.movieId()).isNull();
        assertThat(promotion.altText()).isEqualTo("Ưu đãi cuối tuần");
        assertThat(banners.publicBanners()).anyMatch(row -> row.id().equals(promotion.id()));
    }

    private UUID movie(UUID actor, String title, String trailer) {
        return movies.createMovie(actor, new MovieWriteCommand(title, "Description", 120, "T13", LocalDate.now(),
                null, trailer, "NOW_SHOWING", List.of(), null, null, List.of())).id();
    }
}
