package com.lak.moviebooking.voucher.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class VoucherAdministrationMigrationIT extends AbstractIntegrationTest {
    @Autowired private JdbcTemplate jdbc;

    @Test
    void upgradesExistingVoucherAndRedemptionWithoutLosingHistory() {
        String schema=schema("voucher_upgrade_");
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            migrate(schema,"24");
            UUID user=UUID.randomUUID(), movie=UUID.randomUUID(), cinema=UUID.randomUUID(),
                    auditorium=UUID.randomUUID(), showtime=UUID.randomUUID(), hold=UUID.randomUUID(),
                    booking=UUID.randomUUID(), voucher=UUID.randomUUID(), redemption=UUID.randomUUID();
            jdbc.update("INSERT INTO " + schema + ".users(id,password_hash,full_name,created_at,updated_at) VALUES(?,'hash','Legacy User',now(),now())",user);
            jdbc.update("INSERT INTO " + schema + ".movies(id,title,duration_minutes,age_rating,release_date,status,created_at,updated_at) VALUES(?,'Legacy Movie',90,'P',current_date,'NOW_SHOWING',now(),now())",movie);
            jdbc.update("INSERT INTO " + schema + ".cinemas(id,name,address,city,status,created_at,updated_at) VALUES(?,'Legacy Cinema','Address','HCM','ACTIVE',now(),now())",cinema);
            jdbc.update("INSERT INTO " + schema + ".auditoriums(id,cinema_id,name,screen_format,status,created_at,updated_at) VALUES(?,?,'Room','2D','ACTIVE',now(),now())",auditorium,cinema);
            jdbc.update("INSERT INTO " + schema + ".showtimes(id,movie_id,auditorium_id,start_at,end_at,sales_close_at,status,created_at,updated_at) VALUES(?,?,?,now()+interval '1 day',now()+interval '26 hours',now()+interval '23 hours','SCHEDULED',now(),now())",showtime,movie,auditorium);
            jdbc.update("INSERT INTO " + schema + ".seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at) VALUES(?,?,?,'CONSUMED',now()+interval '5 minutes',now()+interval '7 minutes',now(),now())",hold,user,showtime);
            jdbc.update("INSERT INTO " + schema + ".vouchers(id,code,discount_type,discount_value,status,created_at,updated_at,usage_count) VALUES(?,'LEGACY','FIXED',10000,'ACTIVE',now(),now(),1)",voucher);
            jdbc.update("INSERT INTO " + schema + ".bookings(id,booking_code,user_id,showtime_id,hold_id,voucher_id,voucher_code_snapshot,subtotal,discount_amount,total_amount,status,payment_deadline,hard_deadline,created_at,updated_at) VALUES(?,'LEGACY-BOOKING',?,?,?,?, 'LEGACY',90000,10000,80000,'PENDING_PAYMENT',now()+interval '5 minutes',now()+interval '7 minutes',now(),now())",booking,user,showtime,hold,voucher);
            jdbc.update("INSERT INTO " + schema + ".voucher_redemptions(id,voucher_id,booking_id,user_id,discount_amount,redeemed_at) VALUES(?,?,?,?,10000,now())",redemption,voucher,booking,user);
            migrate(schema,null);
            assertThat(jdbc.queryForObject("SELECT version FROM " + schema + ".vouchers WHERE id=?",Long.class,voucher)).isZero();
            assertThat(jdbc.queryForObject("SELECT usage_count FROM " + schema + ".vouchers WHERE id=?",Integer.class,voucher)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + schema + ".voucher_movies WHERE voucher_id=?",Long.class,voucher)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + schema + ".voucher_cinemas WHERE voucher_id=?",Long.class,voucher)).isZero();
            assertThat(jdbc.queryForObject("SELECT booking_id FROM " + schema + ".voucher_redemptions WHERE id=?",UUID.class,redemption)).isEqualTo(booking);
            assertThat(jdbc.queryForObject("SELECT restoration_reason FROM " + schema + ".voucher_redemptions WHERE id=?",String.class,redemption)).isNull();
        } finally { jdbc.execute("DROP SCHEMA " + schema + " CASCADE"); }
    }

    @Test
    void migratesEmptySchemaToLatestVersion() {
        String schema=schema("voucher_fresh_");
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            migrate(schema,null);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_schema=? AND table_name IN ('vouchers','voucher_redemptions','voucher_movies','voucher_cinemas')",Integer.class,schema)).isEqualTo(4);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.columns WHERE table_schema=? AND table_name='vouchers' AND column_name='version'",Integer.class,schema)).isEqualTo(1);
        } finally { jdbc.execute("DROP SCHEMA " + schema + " CASCADE"); }
    }

    private String schema(String prefix) { return prefix + UUID.randomUUID().toString().replace("-", ""); }
    private void migrate(String schema,String target) {
        var config=Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema);
        if(target!=null) config.target(target);
        config.load().migrate();
    }
}
