package com.lak.moviebooking.cinema.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import com.lak.moviebooking.cinema.application.*;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.identity.application.BranchManagerCommand;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import com.lak.moviebooking.showtime.application.ShowtimeCreateCommand;
import com.lak.moviebooking.showtime.application.ShowtimeManagement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CinemaAdministrationConcurrencyIT extends SeatHoldManagementIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired CinemaAdministration cinemas;
    @Autowired CinemaBranchAdministration branches;
    @Autowired CinemaStaffManagement staff;
    @Autowired ShowtimeManagement showtimes;
    @Autowired PlatformTransactionManager transactions;

    @Test void competingStaffVersionsCommitExactlyOneChange() throws Exception {
        var f=fixture();UUID cinema=cinema(f.showtimeId());
        var command=new CinemaStaffCommand("RACE-001","Test Staff","BOX_OFFICE","ACTIVE",LocalDate.of(2026,1,1),0);
        var record=staff.create(f.firstUserId(),cinema,command);
        race(() -> staff.update(f.firstUserId(),cinema,record.id(),command), () -> staff.update(f.firstUserId(),cinema,record.id(),command), "STAFF_VERSION_CONFLICT");
        assertThat(jdbc.queryForObject("SELECT version FROM cinema_staff WHERE id=?",Long.class,record.id())).isEqualTo(1);
    }

    @Test void competingManagerProvisioningCreatesOneLoginAndOneAssignment() throws Exception {
        var f=fixture();UUID cinema=cinema(f.showtimeId());
        long before=jdbc.queryForObject("SELECT count(*) FROM users",Long.class);
        race(() -> branches.createManager(f.firstUserId(),cinema,new BranchManagerCommand("First Manager","first-race@example.test","race-password-2026")),
                () -> branches.createManager(f.firstUserId(),cinema,new BranchManagerCommand("Second Manager","second-race@example.test","race-password-2026")),"BRANCH_MANAGER_EXISTS");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinema_managers WHERE cinema_id=?",Integer.class,cinema)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users",Long.class)).isEqualTo(before+1);
    }

    @Test void showtimeWaitsForLayoutTransactionAndSnapshotsTheCommittedSeats() throws Exception {
        var f=fixture();UUID cinema=cinema(f.showtimeId());
        var room=cinemas.createAuditorium(f.firstUserId(),cinema,new AuditoriumWriteCommand("Race Room","2D",15,"ACTIVE"));
        UUID movie=jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,f.showtimeId());
        CountDownLatch locked=new CountDownLatch(1), release=new CountDownLatch(1), creating=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var layout=pool.submit(() -> new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                cinemas.replaceSeats(f.firstUserId(),room.id(),List.of(new SeatWriteCommand("Z",1,"STANDARD",null,"ACTIVE")));
                locked.countDown(); await(release);
            }));
            assertThat(locked.await(20,TimeUnit.SECONDS)).isTrue();
            var creation=pool.submit(() -> { creating.countDown(); return showtimes.createShowtime(f.firstUserId(),new ShowtimeCreateCommand(movie,room.id(),Instant.now().plusSeconds(86400),Map.of("STANDARD",90000L))); });
            assertThat(creating.await(10,TimeUnit.SECONDS)).isTrue();
            try {
                org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(15)).untilAsserted(() -> assertThat(jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type='Lock' AND query LIKE '%FOR SHARE OF a%'",Integer.class)).isPositive());
                assertThat(creation.isDone()).isFalse();
            } finally { release.countDown(); }
            layout.get(20,TimeUnit.SECONDS);var showtime=creation.get(20,TimeUnit.SECONDS);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM showtime_seats WHERE showtime_id=?",Integer.class,showtime.id())).isEqualTo(1);
            assertThat(cinemas.layout(room.id()).mutable()).isFalse();
            assertThatThrownBy(() -> cinemas.replaceSeats(f.firstUserId(),room.id(),List.of())).isInstanceOf(ApplicationException.class);
        } finally { release.countDown(); }
    }

    private void race(Runnable first,Runnable second,String conflict) throws Exception {
        CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var one=pool.submit(writer(first,ready,start,conflict));var two=pool.submit(writer(second,ready,start,conflict));
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
            assertThat(List.of(one.get(30,TimeUnit.SECONDS),two.get(30,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
        } finally { start.countDown(); }
    }
    private Callable<Boolean> writer(Runnable action,CountDownLatch ready,CountDownLatch start,String conflict) {
        return () -> { ready.countDown();await(start);try { action.run();return true; } catch(ApplicationException failure) { assertThat(failure.code()).isEqualTo(conflict);return false; } };
    }
    private void await(CountDownLatch latch) {try { if(!latch.await(20,TimeUnit.SECONDS))throw new IllegalStateException("Race timed out"); }catch(InterruptedException failure){Thread.currentThread().interrupt();throw new IllegalStateException(failure);}}
    private UUID cinema(UUID showtime){return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?",UUID.class,showtime);}
}
