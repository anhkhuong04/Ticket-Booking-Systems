package com.lak.moviebooking.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Each scenario owns a disposable schema; immutable evidence is never disabled or rewritten. */
class VoucherAuditReportingMigrationIT extends AbstractIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    private static final List<String> HISTORY=List.of("users","movies","cinemas","auditoriums","seats","showtimes",
            "showtime_seats","seat_holds","bookings","booking_items","vouchers","voucher_redemptions","payments","payment_events","refunds","tickets","audit_logs");

    @Test void upgradesV23WithFinancialVoucherAndAuditHistoryWithoutChangingFactsOrSnapshots() {
        String schema="acceptance_upgrade_"+UUID.randomUUID().toString().replace("-","");
        jdbc.execute("CREATE SCHEMA "+schema);
        try {
            migrate(schema,"23");
            seedHistory(schema);
            var before=snapshot(schema);
            migrate(schema,null);
            assertThat(snapshot(schema)).isEqualTo(before);
            assertThat(jdbc.queryForObject("SELECT scope_type FROM "+schema+".audit_logs",String.class)).isEqualTo("UNKNOWN");
            assertThat(jdbc.queryForObject("SELECT cinema_id IS NULL AND request_id IS NULL FROM "+schema+".audit_logs",Boolean.class)).isTrue();
            assertThat(jdbc.queryForObject("SELECT version FROM "+schema+".vouchers",Long.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT cinema_id IS NULL AND restoration_reason IS NULL FROM "+schema+".voucher_redemptions",Boolean.class)).isTrue();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM "+schema+".voucher_movies",Long.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM "+schema+".voucher_cinemas",Long.class)).isZero();
            assertThat(jdbc.queryForObject("SELECT gross-refunded FROM (SELECT (SELECT sum(amount) FROM "+schema+".payments WHERE status='SUCCESS') gross,(SELECT sum(amount) FROM "+schema+".refunds WHERE status='REFUNDED') refunded) amounts",Long.class)).isZero();
            assertThatThrownBy(()->jdbc.update("UPDATE "+schema+".audit_logs SET action='REWRITTEN'")).isInstanceOf(org.springframework.dao.DataAccessException.class);
            assertThatThrownBy(()->jdbc.update("DELETE FROM "+schema+".audit_logs")).isInstanceOf(org.springframework.dao.DataAccessException.class);
            assertThat(snapshot(schema)).isEqualTo(before);
            assertThat(Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema).load().info().pending()).isEmpty();
        } finally { jdbc.execute("DROP SCHEMA "+schema+" CASCADE"); }
    }
    @Test void migratesEmptySchemaAndValidatesAllChecksumsWithRequiredConstraintsAndIndexes() {
        String schema="acceptance_fresh_"+UUID.randomUUID().toString().replace("-","");
        jdbc.execute("CREATE SCHEMA "+schema);
        try {
            migrate(schema,null);
            var flyway=Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema).load();
            flyway.validate();
            assertThat(flyway.info().pending()).isEmpty();
            assertThat(jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE schemaname=?",String.class,schema))
                    .contains("idx_audit_cinema_time","idx_audit_entity_time","idx_audit_request_id","idx_bookings_reporting_showtime_cursor","idx_bookings_reporting_voucher_cursor");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.triggers WHERE event_object_schema=? AND trigger_name='audit_logs_immutable'",Integer.class,schema)).isEqualTo(2);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM information_schema.table_constraints WHERE table_schema=? AND constraint_name IN ('chk_audit_scope','chk_audit_request_id','chk_voucher_restoration_marker')",Integer.class,schema)).isEqualTo(3);
        } finally { jdbc.execute("DROP SCHEMA "+schema+" CASCADE"); }
    }
    private void migrate(String schema,String target) {
        var config=Flyway.configure().dataSource(jdbc.getDataSource()).schemas(schema).defaultSchema(schema);
        if(target!=null) config.target(target);
        config.load().migrate();
    }
    private Map<String,List<String>> snapshot(String schema) {
        Map<String,List<String>> result=new LinkedHashMap<>();
        for(String table:HISTORY) {
            String remove=switch(table) {
                case "vouchers" -> " - 'version'";
                case "voucher_redemptions" -> " - 'cinema_id' - 'restoration_reason'";
                case "audit_logs" -> " - 'scope_type' - 'cinema_id' - 'request_id'";
                default -> "";
            };
            result.put(table,jdbc.queryForList("SELECT (to_jsonb(t)"+remove+")::text FROM "+schema+"."+table+" t ORDER BY id",String.class));
        }
        return result;
    }
    private void seedHistory(String s) {
        // Fixed IDs and timestamps are synthetic fixtures, never production identifiers.
        jdbc.execute("""
                INSERT INTO %1$s.users(id,password_hash,full_name,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000001','legacy-hash','Legacy Customer','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.movies(id,title,duration_minutes,age_rating,release_date,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000002','Legacy Movie',90,'P','2026-10-01','NOW_SHOWING','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.cinemas(id,name,address,city,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000003','Legacy Cinema','Test Address','HCM','ACTIVE','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.auditoriums(id,cinema_id,name,screen_format,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000004','00000000-0000-0000-0000-000000000003','Legacy Room','2D','ACTIVE','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.seats(id,auditorium_id,row_label,seat_number,seat_type,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000005','00000000-0000-0000-0000-000000000004','A',1,'STANDARD','ACTIVE','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.showtimes(id,movie_id,auditorium_id,start_at,end_at,sales_close_at,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000006','00000000-0000-0000-0000-000000000002','00000000-0000-0000-0000-000000000004','2026-10-14T12:00Z','2026-10-14T13:30Z','2026-10-14T11:55Z','SCHEDULED','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.showtime_seats(id,showtime_id,seat_id,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000007','00000000-0000-0000-0000-000000000006','00000000-0000-0000-0000-000000000005','AVAILABLE','2026-10-01Z','2026-10-01Z');
                INSERT INTO %1$s.seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000008','00000000-0000-0000-0000-000000000001','00000000-0000-0000-0000-000000000006','CONSUMED','2026-10-10T00:05Z','2026-10-10T00:07Z','2026-10-10Z','2026-10-10Z');
                INSERT INTO %1$s.vouchers(id,code,discount_type,discount_value,min_order_amount,usage_count,status,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000009','LEGACY20','FIXED',20000,0,0,'ACTIVE','2026-10-01Z','2026-10-12Z');
                INSERT INTO %1$s.bookings(id,booking_code,user_id,showtime_id,hold_id,voucher_id,voucher_code_snapshot,subtotal,discount_amount,total_amount,status,payment_deadline,hard_deadline,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000010','LEGACY-BOOKING','00000000-0000-0000-0000-000000000001','00000000-0000-0000-0000-000000000006','00000000-0000-0000-0000-000000000008','00000000-0000-0000-0000-000000000009','LEGACY20',90000,20000,70000,'REFUNDED','2026-10-10T00:05Z','2026-10-10T00:07Z','2026-10-10Z','2026-10-12Z');
                INSERT INTO %1$s.booking_items(id,booking_id,showtime_seat_id,seat_label_snapshot,seat_type_snapshot,unit_price,created_at) VALUES('00000000-0000-0000-0000-000000000011','00000000-0000-0000-0000-000000000010','00000000-0000-0000-0000-000000000007','A1','STANDARD',90000,'2026-10-10Z');
                INSERT INTO %1$s.voucher_redemptions(id,voucher_id,user_id,booking_id,discount_amount,redeemed_at,restored_at) VALUES('00000000-0000-0000-0000-000000000012','00000000-0000-0000-0000-000000000009','00000000-0000-0000-0000-000000000001','00000000-0000-0000-0000-000000000010',20000,'2026-10-10Z','2026-10-12Z');
                INSERT INTO %1$s.payments(id,booking_id,provider,provider_transaction_id,provider_event_id,amount,currency,status,paid_at,expires_at,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000013','00000000-0000-0000-0000-000000000010','SANDBOX','legacy-transaction','legacy-event',70000,'VND','SUCCESS','2026-10-10T00:01Z','2026-10-10T00:07Z','2026-10-10Z','2026-10-10T00:01Z');
                INSERT INTO %1$s.payment_events(id,payment_id,provider_event_id,event_type,payload_hash,received_at) VALUES('00000000-0000-0000-0000-000000000014','00000000-0000-0000-0000-000000000013','legacy-event','SUCCESS',repeat('8',64),'2026-10-10T00:01Z');
                INSERT INTO %1$s.refunds(id,booking_id,payment_id,provider,provider_refund_id,amount,reason,status,requested_at,next_attempt_at,refunded_at,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000015','00000000-0000-0000-0000-000000000010','00000000-0000-0000-0000-000000000013','SANDBOX','legacy-refund',70000,'CUSTOMER_REQUEST','REFUNDED','2026-10-12Z','2026-10-12Z','2026-10-12T00:01Z','2026-10-12Z','2026-10-12T00:01Z');
                INSERT INTO %1$s.tickets(id,booking_id,ticket_code,qr_token_hash,status,issued_at,created_at,updated_at) VALUES('00000000-0000-0000-0000-000000000016','00000000-0000-0000-0000-000000000010','LEGACY-TICKET',repeat('7',64),'CANCELLED','2026-10-10T00:01Z','2026-10-10T00:01Z','2026-10-12Z');
                INSERT INTO %1$s.audit_logs(id,actor_id,action,entity_type,entity_id,metadata,created_at) VALUES('00000000-0000-0000-0000-000000000017','00000000-0000-0000-0000-000000000001','LEGACY_CHANGED','voucher','00000000-0000-0000-0000-000000000009','{"status":"ACTIVE","legacy":"preserve verbatim"}','2026-10-10Z');
                """.formatted(s));
    }
}
