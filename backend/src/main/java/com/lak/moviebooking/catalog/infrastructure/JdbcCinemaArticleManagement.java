package com.lak.moviebooking.catalog.infrastructure;

import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.catalog.application.CatalogPage;
import com.lak.moviebooking.catalog.application.CinemaArticle;
import com.lak.moviebooking.catalog.application.CinemaArticleManagement;
import com.lak.moviebooking.common.application.error.ApplicationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcCinemaArticleManagement implements CinemaArticleManagement {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private final AuditLogWriter audit;
    private final Clock clock;

    JdbcCinemaArticleManagement(JdbcTemplate jdbc, NamedParameterJdbcTemplate named, AuditLogWriter audit, Clock clock) {
        this.jdbc = jdbc;
        this.named = named;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CatalogPage<CinemaArticle.Summary> published(CinemaArticle.Category category, int page, int size) {
        String where = " WHERE published_at IS NOT NULL" + (category == null ? "" : " AND category = :category");
        var params = new MapSqlParameterSource();
        if (category != null) params.addValue("category", category.name());
        return page(where, "published_at", params, page, size);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CatalogPage<CinemaArticle.Summary> all(int page, int size) {
        return page("", "updated_at", new MapSqlParameterSource(), page, size);
    }

    private CatalogPage<CinemaArticle.Summary> page(String where, String order, MapSqlParameterSource params, int page, int size) {
        long count = named.queryForObject("SELECT count(*) FROM cinema_articles" + where, params, Long.class);
        params.addValue("size", size).addValue("offset", (long) page * size);
        var rows = named.query("""
                SELECT id, category, title, summary, cover_url, published_at FROM cinema_articles
                """ + where + " ORDER BY " + order + " DESC, id DESC LIMIT :size OFFSET :offset", params,
                (rs, row) -> new CinemaArticle.Summary(rs.getObject("id", UUID.class), category(rs), rs.getString("title"),
                        rs.getString("summary"), rs.getString("cover_url"), publishedAt(rs)));
        return new CatalogPage<>(rows, page, size, count, Math.toIntExact((count + size - 1L) / size));
    }

    @Override
    public CinemaArticle published(UUID id) {
        return select(id, true);
    }

    @Override
    public CinemaArticle find(UUID id) {
        return select(id, false);
    }

    @Override
    @Transactional
    public CinemaArticle create(UUID actor, CinemaArticle.Write article) {
        UUID id = UUID.randomUUID();
        var now = now();
        jdbc.update("""
                INSERT INTO cinema_articles (id, category, title, summary, body, cover_url, published_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, article.category().name(), article.title().strip(), article.summary().strip(), article.body().strip(),
                cover(article.coverUrl()), article.published() ? now : null, now, now);
        audit.recordGlobal(actor, "CINEMA_ARTICLE_CREATED", "cinema_article", id, Map.of());
        return find(id);
    }

    @Override
    @Transactional
    public CinemaArticle update(UUID actor, UUID id, int version, CinemaArticle.Write article) {
        var existing = find(id);
        if (version != existing.version()) throw versionConflict();
        var now = now();
        OffsetDateTime publication = null;
        if (article.published()) {
            publication = existing.publishedAt() == null ? now : existing.publishedAt().atOffset(ZoneOffset.UTC);
        }
        int changed = jdbc.update("""
                UPDATE cinema_articles SET category = ?, title = ?, summary = ?, body = ?, cover_url = ?,
                    published_at = ?, updated_at = ?, version = version + 1
                WHERE id = ? AND version = ?
                """, article.category().name(), article.title().strip(), article.summary().strip(), article.body().strip(),
                cover(article.coverUrl()), publication, now, id, version);
        if (changed == 0) throw versionConflict();
        audit.recordGlobal(actor, "CINEMA_ARTICLE_UPDATED", "cinema_article", id, Map.of());
        return find(id);
    }

    private static ApplicationException versionConflict() {
        return ApplicationException.conflict("ARTICLE_VERSION_CONFLICT", "Article was changed by another editor");
    }

    private CinemaArticle select(UUID id, boolean publicOnly) {
        return jdbc.query("""
                SELECT id, category, title, summary, body, cover_url, published_at, version
                FROM cinema_articles WHERE id = ?
                """ + (publicOnly ? " AND published_at IS NOT NULL" : ""), (rs, row) -> new CinemaArticle(
                rs.getObject("id", UUID.class), category(rs), rs.getString("title"), rs.getString("summary"), rs.getString("body"),
                rs.getString("cover_url"), publishedAt(rs), rs.getInt("version")), id).stream().findFirst()
                .orElseThrow(() -> ApplicationException.notFound("ARTICLE_NOT_FOUND", "Article was not found"));
    }

    private String cover(String value) {
        if (value == null || value.isBlank()) return null;
        String clean = value.strip();
        try {
            URI uri = URI.create(clean);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null) return clean;
        } catch (IllegalArgumentException ignored) {
            // Malformed image URLs use the same validation error.
        }
        throw ApplicationException.businessRule("ARTICLE_COVER_INVALID", "Article cover must use HTTPS");
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }

    private static CinemaArticle.Category category(ResultSet rs) throws SQLException {
        return CinemaArticle.Category.valueOf(rs.getString("category"));
    }

    private static Instant publishedAt(ResultSet rs) throws SQLException {
        var value = rs.getObject("published_at", OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
