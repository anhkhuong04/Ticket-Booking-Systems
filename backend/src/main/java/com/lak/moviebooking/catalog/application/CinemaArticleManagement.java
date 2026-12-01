package com.lak.moviebooking.catalog.application;

import java.util.UUID;

public interface CinemaArticleManagement {
    CatalogPage<CinemaArticle.Summary> published(CinemaArticle.Category category, int page, int size);

    CatalogPage<CinemaArticle.Summary> all(int page, int size);

    CinemaArticle published(UUID id);

    CinemaArticle find(UUID id);

    CinemaArticle create(UUID actor, CinemaArticle.Write article);

    CinemaArticle update(UUID actor, UUID id, int version, CinemaArticle.Write article);
}
