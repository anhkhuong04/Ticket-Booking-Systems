package com.lak.moviebooking.catalog.application;

import java.util.List;
import java.util.UUID;

public interface HomeBannerManagement {
    List<HomeBanner> publicBanners();
    List<HomeBanner> adminBanners();
    HomeBanner create(UUID actorId, HomeBannerCommand command);
    HomeBanner update(UUID actorId, UUID id, int version, HomeBannerCommand command);
    void archive(UUID actorId, UUID id);
    List<HomeBanner> reorder(UUID actorId, List<UUID> orderedIds);
}
