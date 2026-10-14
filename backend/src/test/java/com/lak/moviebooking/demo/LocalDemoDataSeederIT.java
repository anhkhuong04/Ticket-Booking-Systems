package com.lak.moviebooking.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.lak.moviebooking.identity.application.IdentityAuthenticationService;
import com.lak.moviebooking.identity.application.PasswordHasher;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@AutoConfigureMockMvc
@TestPropertySource(properties = "logging.level.org.springframework.jdbc=INFO")
class LocalDemoDataSeederIT extends AbstractIntegrationTest {
    private static final String PASSWORD = "local-manager-demo-2026";
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;
    @Autowired private PasswordHasher hasher;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private IdentityAuthenticationService authentication;
    @Autowired private MockMvc mvc;

    @Test
    void seeds34CompleteBranchesIdempotentlyWithoutEmployeeAccounts() {
        seed();
        Map<String, Integer> first = counts();
        seed();
        assertThat(counts()).isEqualTo(first).containsAllEntriesOf(Map.of(
                "cinemas", 34, "auditoriums", 102, "seats", 8160, "cinema_managers", 34,
                "cinema_staff", 136, "users", 36, "showtimes", 876, "showtime_prices", 2628,
                "showtime_seats", 70080, "vouchers", 3));
        assertThat(count("movies")).isGreaterThanOrEqualTo(35);
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT city) FROM cinemas", Integer.class)).isEqualTo(34);
        assertThat(jdbc.queryForList("SELECT code FROM roles r JOIN user_roles ur ON ur.role_id=r.id GROUP BY code", String.class))
                .containsExactlyInAnyOrder("CINEMA_MANAGER", "SUPER_ADMIN", "CUSTOMER");
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM cinema_managers m WHERE
                (SELECT count(*) FROM staff_cinema_assignments a WHERE a.user_id=m.user_id)=1
                """, Integer.class)).isEqualTo(34);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM cinemas c WHERE
                (SELECT count(*) FROM auditoriums a WHERE a.cinema_id=c.id)=3 AND
                (SELECT count(*) FROM cinema_staff s WHERE s.cinema_id=c.id)=4 AND
                EXISTS (SELECT 1 FROM auditoriums a JOIN showtimes st ON st.auditorium_id=a.id WHERE a.cinema_id=c.id)
                """, Integer.class)).isEqualTo(34);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinema_staff s JOIN users u ON u.id=s.id", Integer.class)).isZero();
        for (String hash : jdbc.queryForList("SELECT password_hash FROM users", String.class)) {
            assertThat(hash).startsWith("$2");
            assertThat(hasher.matches(PASSWORD, hash)).isTrue();
        }
        assertThat(count("bookings")).isZero();
        assertThat(count("payments")).isZero();
        assertThat(count("tickets")).isZero();
    }

    @Test
    void seededLoginHonorsOneBranchScopeAndLockedIdentity() throws Exception {
        seed();
        String token = authentication.login("manager.ha-noi@lak.example", PASSWORD).session().accessToken();
        mvc.perform(get("/api/admin/cinemas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/admin/cinemas/{id}/auditoriums", id("cinema:cgv-022")).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mvc.perform(get("/api/admin/cinemas/{id}/auditoriums", id("cinema:cgv-001")).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        String admin = authentication.login("admin@lak.example", PASSWORD).session().accessToken();
        mvc.perform(get("/api/admin/cinemas").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(34));
        jdbc.update("UPDATE users SET status='LOCKED' WHERE id=?", id("manager:ha-noi"));
        seed();
        mvc.perform(get("/api/admin/cinemas").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    void rerunPreservesManualEditsAndExistingShowtimeSnapshots() {
        seed();
        UUID manager = id("manager:ha-noi");
        UUID room = id("auditorium:cgv-022:room-1");
        String changedHash = hasher.hash("a-changed-local-password");
        jdbc.update("UPDATE users SET password_hash=?,status='LOCKED' WHERE id=?", changedHash, manager);
        jdbc.update("UPDATE cinemas SET name='Edited branch',status='INACTIVE' WHERE id=?", id("cinema:cgv-022"));
        jdbc.update("UPDATE auditoriums SET name='Edited room',cleanup_minutes=30 WHERE id=?", room);
        jdbc.update("UPDATE cinema_staff SET status='INACTIVE',full_name='Edited employee' WHERE cinema_id=?", id("cinema:cgv-022"));
        jdbc.update("UPDATE vouchers SET status='INACTIVE',discount_value=15 WHERE code='DEMO10'");
        jdbc.update("UPDATE showtime_prices SET price=95000 WHERE seat_type='STANDARD'");
        jdbc.update("UPDATE showtime_seats SET status='BLOCKED' WHERE seat_id=?", id("seat:" + room + ":A1"));
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO seats(id,auditorium_id,row_label,seat_number,seat_type,status,created_at,updated_at)
                VALUES (?,?,'Z',1,'STANDARD','ACTIVE',?,?)
                """, UUID.randomUUID(), room, now, now);
        String snapshots = fingerprint("showtime_seats");
        String prices = fingerprint("showtime_prices");
        seed();
        assertThat(fingerprint("showtime_seats")).isEqualTo(snapshots);
        assertThat(fingerprint("showtime_prices")).isEqualTo(prices);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?", String.class, manager)).isEqualTo(changedHash);
        assertThat(jdbc.queryForObject("SELECT name FROM cinemas WHERE id=?", String.class, id("cinema:cgv-022"))).isEqualTo("Edited branch");
        assertThat(jdbc.queryForObject("SELECT name FROM auditoriums WHERE id=?", String.class, room)).isEqualTo("Edited room");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinema_staff WHERE full_name='Edited employee' AND status='INACTIVE'", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT discount_value FROM vouchers WHERE code='DEMO10'", Long.class)).isEqualTo(15);
    }

    @Test
    void migrates85LegacySamplesKeepingReferencedAndCustomizedBranches() throws Exception {
        try (var input = new ClassPathResource("demo/cgv-cinemas.json").getInputStream()) {
            List<Map<String, Object>> old = JsonMapper.builder().build().readValue(input, new TypeReference<>() { });
            for (Map<String, Object> branch : old) {
                String name = "LAK " + branch.get("branch");
                insertCinema(id("cinema:" + branch.get("key")), name, name + ", " + branch.get("city"), branch.get("city").toString());
            }
        }
        UUID historical = id("cinema:cgv-002");
        UUID customized = id("cinema:cgv-003");
        UUID custom = UUID.randomUUID();
        UUID originalHanoi = UUID.fromString("63140c45-3bd3-3f0d-8f8f-a6476144096f");
        UUID originalHcm = UUID.fromString("229e6a35-4602-314c-8cf2-b023fb261882");
        insertCinema(originalHanoi, "LAK Cinema Cầu Giấy", "88 Trần Thái Tông", "Hà Nội");
        insertCinema(originalHcm, "LAK Cinema Quận 1", "12 Nguyễn Huệ", "Hồ Chí Minh");
        jdbc.update("""
                INSERT INTO auditoriums(id,cinema_id,name,screen_format,cleanup_minutes,status,created_at,updated_at)
                VALUES (?,?,'Original room','2D',15,'ACTIVE',?,?)
                """, UUID.randomUUID(), originalHanoi, clock.instant().atOffset(ZoneOffset.UTC), clock.instant().atOffset(ZoneOffset.UTC));
        insertCinema(custom, "User branch", "User address", "User city");
        jdbc.update("UPDATE cinemas SET name='User renamed sample' WHERE id=?", customized);
        jdbc.update("""
                INSERT INTO audit_logs(id,action,entity_type,entity_id,created_at,scope_type,cinema_id)
                VALUES (?,'CINEMA_UPDATED','CINEMA',?,?,'CINEMA',?)
                """, UUID.randomUUID(), historical, clock.instant().atOffset(ZoneOffset.UTC), historical);
        String audit = fingerprint("audit_logs");
        seed();
        assertThat(count("cinemas")).isEqualTo(38);
        assertThat(jdbc.queryForObject("SELECT status FROM cinemas WHERE id=?", String.class, originalHanoi)).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinemas WHERE id=?", Integer.class, originalHcm)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM cinemas WHERE id=?", String.class, historical)).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT name FROM cinemas WHERE id=?", String.class, customized)).isEqualTo("User renamed sample");
        assertThat(jdbc.queryForObject("SELECT name FROM cinemas WHERE id=?", String.class, custom)).isEqualTo("User branch");
        assertThat(jdbc.queryForObject("SELECT name FROM cinemas WHERE id=?", String.class, id("cinema:cgv-001"))).isEqualTo("LAK Thành phố Hồ Chí Minh");
        assertThat(fingerprint("audit_logs")).isEqualTo(audit);
        Map<String, Integer> first = counts();
        seed();
        assertThat(counts()).isEqualTo(first);
    }

    @Test
    void emailCollisionRollsBackSeedAndNeverElevatesExistingCustomer() {
        UUID customer = authentication.register("Existing customer", "manager.ha-noi@lak.example", PASSWORD).session().user().id();
        insertCinema(id("cinema:cgv-002"), "LAK Crescent Mall", "LAK Crescent Mall, TP. Hồ Chí Minh", "TP. Hồ Chí Minh");
        Map<String, Integer> before = counts();
        assertThatThrownBy(this::seed).isInstanceOf(IllegalStateException.class).hasMessageContaining("conflicts");
        assertThat(counts()).isEqualTo(before);
        assertThat(jdbc.queryForList("SELECT r.code FROM roles r JOIN user_roles ur ON ur.role_id=r.id WHERE ur.user_id=?", String.class, customer))
                .containsExactly("CUSTOMER");
    }

    @Test
    void rerunDoesNotRestoreRevokedManagerRole() {
        seed();
        jdbc.update("DELETE FROM user_roles WHERE user_id=?", id("manager:ha-noi"));
        Map<String, Integer> before = counts();
        assertThatThrownBy(this::seed).isInstanceOf(IllegalStateException.class).hasMessageContaining("conflicts");
        assertThat(counts()).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_roles WHERE user_id=?", Integer.class, id("manager:ha-noi"))).isZero();
    }

    @Test
    void databaseRejectsSecondBranchAndDuplicateManagerAndUnlinkedRegistry() {
        seed();
        UUID manager = id("manager:ha-noi");
        UUID hanoi = id("cinema:cgv-022");
        UUID hcm = id("cinema:cgv-001");
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES (?,?,?)", manager, hcm, now))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE staff_cinema_assignments SET cinema_id=? WHERE user_id=?", hcm, manager))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO cinema_managers(cinema_id,user_id,assigned_at) VALUES (?,?,?)", hanoi, id("account:customer"), now))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,? FROM roles WHERE code='SUPER_ADMIN'
                """, manager, now)).isInstanceOf(DataIntegrityViolationException.class);
        UUID extra = authentication.register("Extra customer", "extra-manager@lak.example", PASSWORD).session().user().id();
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES (?,?,?)", extra, hanoi, now);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,? FROM roles WHERE code='CINEMA_MANAGER'
                """, extra, now)).isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("DELETE FROM cinema_managers WHERE cinema_id=?", hcm);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO cinema_managers(cinema_id,user_id,assigned_at) VALUES (?,?,?)", hcm, id("account:customer"), now))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void seed() {
        new TransactionTemplate(transactions).executeWithoutResult(tx ->
                new LocalDemoDataSeeder(jdbc, clock, hasher, PASSWORD).run(new DefaultApplicationArguments(new String[0])));
    }

    private void insertCinema(UUID id, String name, String address, String city) {
        OffsetDateTime now = clock.instant().atOffset(ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO cinemas(id,name,address,city,timezone,status,created_at,updated_at)
                VALUES (?,?,?,?,'Asia/Ho_Chi_Minh','ACTIVE',?,?)
                """, id, name, address, city, now, now);
    }

    private Map<String, Integer> counts() {
        var counts = new java.util.LinkedHashMap<String, Integer>();
        for (String table : List.of("movies", "cinemas", "auditoriums", "seats", "users", "user_roles", "staff_cinema_assignments",
                "cinema_managers", "cinema_staff", "showtimes", "showtime_prices", "showtime_seats", "vouchers", "price_profiles", "price_rules")) {
            counts.put(table, count(table));
        }
        return counts;
    }

    private int count(String table) { return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class); }
    private String fingerprint(String table) {
        return jdbc.queryForObject("SELECT md5(string_agg(row_to_json(t)::text, '' ORDER BY id)) FROM " + table + " t", String.class);
    }
    private UUID id(String key) { return UUID.nameUUIDFromBytes(("lak-demo:" + key).getBytes(StandardCharsets.UTF_8)); }
}
