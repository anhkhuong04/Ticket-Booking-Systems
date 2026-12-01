package com.lak.moviebooking.catalog.api;

import java.util.UUID;

import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.catalog.application.CatalogPage;
import com.lak.moviebooking.catalog.application.CinemaArticle;
import com.lak.moviebooking.catalog.application.CinemaArticleManagement;
import com.lak.moviebooking.common.api.pagination.PageResponse;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CinemaArticleController {
    private static final String ADMIN_PATH = "/admin/editorial/articles";
    private final CinemaArticleManagement articles;
    private final CinemaScopeAuthorizer authorizer;

    public CinemaArticleController(CinemaArticleManagement articles, CinemaScopeAuthorizer authorizer) {
        this.articles = articles;
        this.authorizer = authorizer;
    }

    @GetMapping("/editorial/articles")
    PageResponse<CinemaArticle.Summary> list(@RequestParam(required = false) CinemaArticle.Category category,
            @RequestParam(defaultValue = "0") @Min(0) int page, @RequestParam(defaultValue = "12") @Min(1) @Max(100) int size) {
        return response(articles.published(category, page, size));
    }

    @GetMapping("/editorial/articles/{id}")
    CinemaArticle detail(@PathVariable UUID id) {
        return articles.published(id);
    }

    @GetMapping(ADMIN_PATH)
    PageResponse<CinemaArticle.Summary> adminList(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam(defaultValue = "0") @Min(0) int page, @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        requireAdmin(actor);
        return response(articles.all(page, size));
    }

    @GetMapping(ADMIN_PATH + "/{id}")
    CinemaArticle adminDetail(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id) {
        requireAdmin(actor);
        return articles.find(id);
    }

    @PostMapping(ADMIN_PATH)
    @ResponseStatus(HttpStatus.CREATED)
    CinemaArticle create(@AuthenticationPrincipal AuthenticatedPrincipal actor, @Valid @RequestBody ArticleRequest request) {
        requireAdmin(actor);
        return articles.create(actor.userId(), request.toWrite());
    }

    @PutMapping(ADMIN_PATH + "/{id}")
    CinemaArticle update(@AuthenticationPrincipal AuthenticatedPrincipal actor, @PathVariable UUID id,
            @Valid @RequestBody ArticleRequest request) {
        requireAdmin(actor);
        return articles.update(actor.userId(), id, request.version(), request.toWrite());
    }

    private void requireAdmin(AuthenticatedPrincipal actor) {
        authorizer.requireSuperAdmin(actor, "/api" + ADMIN_PATH);
    }

    private PageResponse<CinemaArticle.Summary> response(CatalogPage<CinemaArticle.Summary> result) {
        return new PageResponse<>(result.content(), result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    record ArticleRequest(@NotNull CinemaArticle.Category category, @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 320) String summary, @NotBlank @Size(max = 20000) String body,
            @Size(max = 2048) String coverUrl, @Size(max = 2048) String sourceUrl, boolean published, @NotNull @Min(0) Integer version) {
        CinemaArticle.Write toWrite() {
            return new CinemaArticle.Write(category, title, summary, body, coverUrl, sourceUrl, published);
        }
    }
}
