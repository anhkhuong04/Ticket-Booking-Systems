package com.lak.moviebooking.catalog.infrastructure;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.catalog.application.HomeBanner;
import com.lak.moviebooking.catalog.application.HomeBannerCommand;
import com.lak.moviebooking.catalog.application.HomeBannerManagement;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.common.config.CloudinaryProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcHomeBannerManagement implements HomeBannerManagement {
    private static final String SELECT = """
            SELECT b.id, b.movie_id, m.title AS movie_title, m.age_rating, m.duration_minutes,
                   b.image_url, b.alt_text, b.media_type, m.trailer_url, b.status, b.sort_order,
                   b.starts_at, b.ends_at, b.version
            FROM home_banners b LEFT JOIN movies m ON m.id = b.movie_id
            """;
    private static final RowMapper<HomeBanner> MAPPER = (rs, row) -> new HomeBanner(
            rs.getObject("id", UUID.class), rs.getObject("movie_id", UUID.class), rs.getString("movie_title"),
            rs.getString("age_rating"), rs.getObject("duration_minutes", Integer.class), rs.getString("image_url"), rs.getString("alt_text"),
            rs.getString("media_type"), rs.getString("trailer_url"), rs.getString("status"),
            rs.getInt("sort_order"), instant(rs.getObject("starts_at", OffsetDateTime.class)),
            instant(rs.getObject("ends_at", OffsetDateTime.class)), rs.getInt("version"));

    private final JdbcTemplate jdbc;
    private final AuditLogWriter audit;
    private final CloudinaryProperties cloudinary;
    private final Clock clock;

    JdbcHomeBannerManagement(JdbcTemplate jdbc, AuditLogWriter audit, CloudinaryProperties cloudinary, Clock clock) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.cloudinary = cloudinary;
        this.clock = clock;
    }

    @Override
    public List<HomeBanner> publicBanners() {
        return jdbc.query(SELECT + """
                WHERE b.status = 'PUBLISHED' AND (b.movie_id IS NULL OR m.status <> 'ARCHIVED')
                  AND (b.starts_at IS NULL OR b.starts_at <= ?)
                  AND (b.ends_at IS NULL OR b.ends_at > ?)
                  AND (b.media_type = 'IMAGE' OR m.trailer_url LIKE ?)
                ORDER BY b.sort_order, b.created_at, b.id LIMIT 4
                """, MAPPER, now(), now(), "https://res.cloudinary.com/" + cloudinary.cloudName() + "/video/upload/%");
    }

    @Override
    public List<HomeBanner> adminBanners() {
        return jdbc.query(SELECT + " WHERE b.status <> 'ARCHIVED' ORDER BY b.sort_order, b.created_at, b.id", MAPPER);
    }

    @Override
    @Transactional
    public HomeBanner create(UUID actorId, HomeBannerCommand command) {
        validate(command);
        UUID id = UUID.randomUUID();
        OffsetDateTime now = now();
        jdbc.update("""
                INSERT INTO home_banners (id, movie_id, image_url, alt_text, media_type, status, sort_order, starts_at,
                    ends_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, command.movieId(), command.imageUrl().trim(), nullable(command.altText()), command.mediaType(), command.status(),
                command.sortOrder(), at(command.startsAt()), at(command.endsAt()), now, now);
        audit.recordGlobal(actorId, "HOME_BANNER_CREATED", "home_banner", id, Map.of("status", command.status()));
        return find(id);
    }

    @Override
    @Transactional
    public HomeBanner update(UUID actorId, UUID id, int version, HomeBannerCommand command) {
        validate(command);
        HomeBanner before = find(id);
        int changed = jdbc.update("""
                UPDATE home_banners SET movie_id = ?, image_url = ?, alt_text = ?, media_type = ?, status = ?, sort_order = ?,
                    starts_at = ?, ends_at = ?, version = version + 1, updated_at = ?
                WHERE id = ? AND version = ? AND status <> 'ARCHIVED'
                """, command.movieId(), command.imageUrl().trim(), nullable(command.altText()), command.mediaType(), command.status(),
                command.sortOrder(), at(command.startsAt()), at(command.endsAt()), now(), id, version);
        if (changed != 1) throw ApplicationException.conflict("BANNER_VERSION_CONFLICT", "Banner changed; reload and retry");
        audit.recordGlobal(actorId, "HOME_BANNER_UPDATED", "home_banner", id, com.lak.moviebooking.audit.application.AuditRecord.statusChanges(before.status(), command.status()));
        return find(id);
    }

    @Override
    @Transactional
    public void archive(UUID actorId, UUID id) {
        int changed = jdbc.update("UPDATE home_banners SET status = 'ARCHIVED', version = version + 1, updated_at = ? WHERE id = ? AND status <> 'ARCHIVED'", now(), id);
        if (changed != 1) throw ApplicationException.notFound("BANNER_NOT_FOUND", "Banner was not found");
        audit.recordGlobal(actorId, "HOME_BANNER_ARCHIVED", "home_banner", id, Map.of());
    }

    @Override
    @Transactional
    public List<HomeBanner> reorder(UUID actorId, List<UUID> orderedIds) {
        List<UUID> existing = jdbc.query("SELECT id FROM home_banners WHERE status <> 'ARCHIVED' ORDER BY id FOR UPDATE",
                (rs, row) -> rs.getObject("id", UUID.class));
        if (orderedIds == null || orderedIds.size() != existing.size() || !Set.copyOf(orderedIds).equals(Set.copyOf(existing))) {
            throw ApplicationException.businessRule("BANNER_ORDER_INVALID", "Order must contain every active banner exactly once");
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            jdbc.update("UPDATE home_banners SET sort_order = ?, version = version + 1, updated_at = ? WHERE id = ?", i, now(), orderedIds.get(i));
        }
        audit.recordGlobal(actorId, "HOME_BANNERS_REORDERED", "home_banner", null, Map.of("count", String.valueOf(orderedIds.size())));
        return adminBanners();
    }

    private HomeBanner find(UUID id) {
        return jdbc.query(SELECT + " WHERE b.id = ?", MAPPER, id).stream().findFirst()
                .orElseThrow(() -> ApplicationException.notFound("BANNER_NOT_FOUND", "Banner was not found"));
    }

    private void validate(HomeBannerCommand command) {
        if (command.imageUrl() == null || command.mediaType() == null
                || command.status() == null || command.sortOrder() < 0 || command.sortOrder() > 1000) {
            throw ApplicationException.businessRule("BANNER_INVALID", "Invalid banner fields");
        }
        if (!Set.of("IMAGE", "VIDEO").contains(command.mediaType()) || !Set.of("DRAFT", "PUBLISHED").contains(command.status())
                || (command.startsAt() != null && command.endsAt() != null && !command.startsAt().isBefore(command.endsAt()))) {
            throw ApplicationException.businessRule("BANNER_INVALID", "Invalid banner type, status or schedule");
        }
        if (command.movieId() == null && (!"IMAGE".equals(command.mediaType()) || command.altText() == null
                || command.altText().isBlank() || command.altText().length() > 255)) {
            throw ApplicationException.businessRule("BANNER_INVALID", "Standalone image banners require descriptive text");
        }
        try {
            URI url = URI.create(command.imageUrl().trim());
            if (!"https".equals(url.getScheme()) || !"res.cloudinary.com".equals(url.getHost())
                    || cloudinary.cloudName() == null
                    || !url.getPath().startsWith("/" + cloudinary.cloudName() + "/image/upload/")) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw ApplicationException.businessRule("BANNER_IMAGE_INVALID", "Use an uploaded Cloudinary image");
        }
        if (command.movieId() == null) return;
        List<Map<String, Object>> movies = jdbc.queryForList("SELECT status, trailer_url FROM movies WHERE id = ?", command.movieId());
        if (movies.isEmpty() || "ARCHIVED".equals(movies.getFirst().get("status"))) {
            throw ApplicationException.businessRule("BANNER_MOVIE_INVALID", "Choose an active movie");
        }
        if ("PUBLISHED".equals(command.status()) && "VIDEO".equals(command.mediaType())
                && (movies.getFirst().get("trailer_url") == null || movies.getFirst().get("trailer_url").toString().isBlank())) {
            throw ApplicationException.businessRule("BANNER_TRAILER_REQUIRED", "Upload a movie trailer before publishing this video banner");
        }
        if ("PUBLISHED".equals(command.status()) && "VIDEO".equals(command.mediaType())) {
            String trailer = movies.getFirst().get("trailer_url").toString();
            try {
                URI url = URI.create(trailer);
                if (!"https".equals(url.getScheme()) || !"res.cloudinary.com".equals(url.getHost())
                        || !url.getPath().startsWith("/" + cloudinary.cloudName() + "/video/upload/")) {
                    throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException exception) {
                throw ApplicationException.businessRule("BANNER_TRAILER_INVALID", "Use an uploaded Cloudinary video trailer");
            }
        }
    }

    private OffsetDateTime now() { return OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC); }
    private static String nullable(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static OffsetDateTime at(Instant instant) { return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC); }
    private static Instant instant(OffsetDateTime date) { return date == null ? null : date.toInstant(); }
}
