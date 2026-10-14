package com.lak.moviebooking.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CinemaManagerScopeConcurrencyIT extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private Clock clock;

    @Test
    @Timeout(30)
    void registrationRacingSecondScopeCommitsOnlyOneWriter() throws Exception {
        UUID user = user();
        UUID first = cinema();
        UUID second = cinema();
        assign(user, first);
        grantManager(user);
        race(() -> register(user, first), () -> assign(user, second));
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM cinema_managers m JOIN staff_cinema_assignments a ON a.user_id=m.user_id
                WHERE a.cinema_id<>m.cinema_id
                """, Integer.class)).isZero();
    }

    @Test
    @Timeout(30)
    void registrationRacingManagerRoleGrantCommitsOnlyOneWriter() throws Exception {
        UUID first = user();
        UUID second = user();
        UUID cinema = cinema();
        assign(first, cinema);
        assign(second, cinema);
        grantManager(first);
        race(() -> register(first, cinema), () -> grantManager(second));
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM cinema_managers m JOIN staff_cinema_assignments a ON a.cinema_id=m.cinema_id
                JOIN user_roles ur ON ur.user_id=a.user_id JOIN roles r ON r.id=ur.role_id
                WHERE a.user_id<>m.user_id AND r.code='CINEMA_MANAGER'
                """, Integer.class)).isZero();
    }

    private void race(Runnable first, Runnable second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = List.of(executor.submit(writer(first, ready, start)), executor.submit(writer(second, ready, start)));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            int committed = 0;
            for (var future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) committed++;
            }
            assertThat(committed).isEqualTo(1);
        } finally {
            start.countDown();
        }
    }

    private Callable<Boolean> writer(Runnable write, CountDownLatch ready, CountDownLatch start) {
        return () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Race did not start");
            try {
                new TransactionTemplate(transactions).executeWithoutResult(tx -> write.run());
                return true;
            } catch (DataIntegrityViolationException expected) {
                return false;
            }
        };
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,password_hash,full_name,status,created_at,updated_at) VALUES (?,'test-only','Manager','ACTIVE',?,?)", id, now(), now());
        return id;
    }
    private UUID cinema() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO cinemas(id,name,address,city,timezone,status,created_at,updated_at)
                VALUES (?,'Test cinema','Test address','Test city','Asia/Ho_Chi_Minh','ACTIVE',?,?)
                """, id, now(), now());
        return id;
    }
    private void assign(UUID user, UUID cinema) {
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES (?,?,?)", user, cinema, now());
    }
    private void register(UUID user, UUID cinema) {
        jdbc.update("INSERT INTO cinema_managers(user_id,cinema_id,assigned_at) VALUES (?,?,?)", user, cinema, now());
    }
    private void grantManager(UUID user) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,? FROM roles WHERE code='CINEMA_MANAGER'", user, now());
    }
    private OffsetDateTime now() { return clock.instant().atOffset(ZoneOffset.UTC); }
}
