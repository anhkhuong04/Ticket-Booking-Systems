package com.lak.moviebooking.catalog.api;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@AutoConfigureMockMvc
class CinemaArticleIT extends AbstractIntegrationTest {

    private static final String PUBLIC = "/api/editorial/articles";
    private static final String ADMIN = "/api/admin/editorial/articles";
    private static final String BODY = "Chọn định dạng chiếu phù hợp với buổi xem phim.";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired AccessTokenIssuer tokens;

    @Test
    void exposesAnArticleOnlyWhilePublishedAndRejectsStaleEdits() throws Exception {
        String admin = bearer("SUPER_ADMIN");
        String created = mvc.perform(post(ADMIN).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(false, 0)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(0))
                .andReturn().getResponse().getContentAsString();
        String id = JsonMapper.builder().build().readTree(created).get("id").asString();

        mvc.perform(get(ADMIN).header(AUTHORIZATION, admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(id));
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(PUBLIC + "/{id}", id)).andExpect(status().isNotFound());

        mvc.perform(put(ADMIN + "/{id}", id).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(true, 0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());
        mvc.perform(get(PUBLIC).param("category", "BLOG")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(id))
                .andExpect(jsonPath("$.content[0].body").doesNotExist());
        mvc.perform(get(PUBLIC).param("category", "NEWS")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(PUBLIC + "/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value(BODY))
                .andExpect(jsonPath("$.coverUrl").value("/editorial/example.webp"))
                .andExpect(jsonPath("$.sourceUrl").value("https://example.test/article"));

        mvc.perform(put(ADMIN + "/{id}", id).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(false, 0)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ARTICLE_VERSION_CONFLICT"));
        mvc.perform(put(ADMIN + "/{id}", id).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(false, 1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        mvc.perform(get(PUBLIC + "/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void hidesOtherCategoriesWithoutDeletingTheirContent() throws Exception {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO cinema_articles (id, category, title, summary, body, published_at, created_at, updated_at)
                VALUES (?, 'NEWS', 'Legacy news', 'Summary', 'Saved body', now(), now(), now())
                """, id);
        String admin = bearer("SUPER_ADMIN");

        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(PUBLIC + "/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get(ADMIN).header(AUTHORIZATION, admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(post(ADMIN).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(true, 0).replace("\"BLOG\"", "\"NEWS\"")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("ARTICLE_CATEGORY_UNAVAILABLE"));
        mvc.perform(post(ADMIN).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON)
                        .content(article(true, 0).replace("https://example.test/article", "javascript:alert(1)")))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("ARTICLE_SOURCE_INVALID"));
    }

    @Test
    void limitsEditorialManagementToSuperAdmins() throws Exception {
        mvc.perform(post(ADMIN).contentType(APPLICATION_JSON).content(article(true, 0)))
                .andExpect(status().isUnauthorized());
        String manager = bearer("CINEMA_MANAGER");
        mvc.perform(get(ADMIN).header(AUTHORIZATION, manager)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).header(AUTHORIZATION, manager).contentType(APPLICATION_JSON).content(article(true, 0)))
                .andExpect(status().isForbidden());
    }

    private String bearer(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, full_name, status, created_at, updated_at)
                VALUES (?, ?, 'not-used', 'Editorial Tester', 'ACTIVE', now(), now())
                """, id, id + "@example.test");
        jdbc.update("""
                INSERT INTO user_roles (user_id, role_id, assigned_at) SELECT ?, id, now() FROM roles WHERE code = ?
                """, id, role);
        return "Bearer " + tokens.issue(id, Set.of(role), Instant.now());
    }

    private static String article(boolean published, int version) {
        return """
                {"category":"BLOG","title":"Chọn định dạng chiếu","summary":"Gợi ý cho buổi xem phim.",
                 "body":"%s","coverUrl":"/editorial/example.webp","sourceUrl":"https://example.test/article",
                 "published":%s,"version":%d}
                """.formatted(BODY, published, version);
    }
}
