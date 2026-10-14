package com.lak.moviebooking.demo;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.identity.application.PasswordHasher;
import org.springframework.jdbc.core.JdbcTemplate;

/** Technical local bootstrap; normal staff management must use module application ports. */
final class LocalBranchStaffSeeder {
    private static final List<String> POSITIONS = List.of(
            "BOX_OFFICE", "TICKET_ATTENDANT", "PROJECTIONIST", "CUSTOMER_SERVICE");
    private final JdbcTemplate jdbc;
    private final PasswordHasher passwordHasher;
    private final String password;

    LocalBranchStaffSeeder(JdbcTemplate jdbc, PasswordHasher passwordHasher, String password) {
        if (password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Local manager password must have at least 12 characters and at most 72 UTF-8 bytes");
        }
        this.jdbc = jdbc;
        this.passwordHasher = passwordHasher;
        this.password = password;
    }

    void seedSystemAccounts(OffsetDateTime now) {
        seedAccount(id("account:admin"), "admin@lak.example", "Quản trị mẫu", "SUPER_ADMIN", now);
        seedAccount(id("account:customer"), "customer@lak.example", "Khách hàng mẫu", "CUSTOMER", now);
    }

    void seed(UUID cinemaId, String provinceKey, String city, OffsetDateTime now) {
        UUID userId = id("manager:" + provinceKey);
        List<UUID> registered = jdbc.queryForList("SELECT user_id FROM cinema_managers WHERE cinema_id=?", UUID.class, cinemaId);
        if (!registered.isEmpty() && !registered.equals(List.of(userId))) {
            throw conflict();
        }
        boolean exists = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM users WHERE id=?)", Boolean.class, userId));
        if (!exists) {
            seedAccount(userId, "manager." + provinceKey + "@lak.example", "Quản lý mẫu " + city, "CINEMA_MANAGER", now);
            jdbc.update("INSERT INTO staff_cinema_assignments (user_id,cinema_id,assigned_at) VALUES (?,?,?)", userId, cinemaId, now);
        }
        // Never repair a revoked role/scope or reset a password/lock on a later startup.
        Set<String> roles = Set.copyOf(jdbc.queryForList("""
                SELECT r.code FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=?
                """, String.class, userId));
        List<UUID> scopes = jdbc.queryForList("SELECT cinema_id FROM staff_cinema_assignments WHERE user_id=?", UUID.class, userId);
        if (!roles.equals(Set.of("CINEMA_MANAGER")) || !scopes.equals(List.of(cinemaId))) {
            throw conflict();
        }
        jdbc.update("""
                INSERT INTO cinema_managers (cinema_id,user_id,assigned_at) VALUES (?,?,?)
                ON CONFLICT (cinema_id) DO NOTHING
                """, cinemaId, userId, now);
        for (int index = 0; index < POSITIONS.size(); index++) {
            String code = "DEMO-" + provinceKey + "-" + (index + 1);
            jdbc.update("""
                    INSERT INTO cinema_staff (id,cinema_id,employee_code,full_name,position,status,joined_on,created_at,updated_at)
                    VALUES (?,?,?,?,?,'ACTIVE',?,?,?) ON CONFLICT (id) DO NOTHING
                    """, id("staff:" + code), cinemaId, code, "Nhân viên mẫu " + (index + 1) + " — " + city,
                    POSITIONS.get(index), LocalDate.of(2026, 1, 1), now, now);
        }
    }

    private void seedAccount(UUID userId, String email, String name, String role, OffsetDateTime now) {
        boolean exists = Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM users WHERE id=?)", Boolean.class, userId));
        if (!exists) {
            if (Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM users WHERE email=?)", Boolean.class, email))) {
                throw conflict();
            }
            jdbc.update("""
                    INSERT INTO users (id,email,password_hash,full_name,status,created_at,updated_at)
                    VALUES (?,?,?,?,'ACTIVE',?,?)
                    """, userId, email, passwordHasher.hash(password), name, now, now);
            jdbc.update("""
                    INSERT INTO user_roles (user_id,role_id,assigned_at) SELECT ?,id,? FROM roles WHERE code=?
                    """, userId, now, role);
        }
        Set<String> roles = Set.copyOf(jdbc.queryForList("""
                SELECT r.code FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=?
                """, String.class, userId));
        if (!roles.equals(Set.of(role))) {
            throw conflict();
        }
    }

    private IllegalStateException conflict() {
        return new IllegalStateException("Local manager seed conflicts with existing identity or branch scope; review assignments manually");
    }

    private UUID id(String key) {
        return UUID.nameUUIDFromBytes(("lak-demo:" + key).getBytes(StandardCharsets.UTF_8));
    }
}
