package com.lak.moviebooking.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import jakarta.servlet.http.Cookie;

import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.payment.application.PaymentManagement;
import com.lak.moviebooking.refund.application.RefundManagement;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.support.integration.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Exercises the revenue journey through the HTTP boundary against PostgreSQL and Redis Testcontainers.
 * Focused component tests cover the isolated Redis/WebSocket failure behavior used by this journey.
 */
@AutoConfigureMockMvc
@TestPropertySource(properties = "app.payment.sandbox.simulation-enabled=true")
class RevenueJourneyE2EIT extends AbstractIntegrationTest {

    private static final String SANDBOX_SECRET = "local-development-secret-must-be-replaced";
    private static final UUID TICKET_STAFF_ROLE_ID = UUID.fromString("00000000-0000-0000-0000-000000000102");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AccessTokenIssuer accessTokens;
    @Autowired private SeatHoldManagement seatHolds;
    @Autowired private PaymentManagement payments;
    @Autowired private RefundManagement refunds;

    @Test
    void scopedVoucherJourneyRetainsFinancialHistoryThroughRetryRefundAuditAndCsv() throws Exception {
        Customer customer=registerLoginAndRefresh("voucher-customer");
        Customer admin=superAdmin();
        Fixture own=adminFixture(admin), other=adminFixture(admin);
        String manager=managerToken(own.cinemaId());
        JsonNode voucher=postJson("/api/admin/vouchers",admin.accessToken(),null,"""
                {"code":" journey20 ","discountType":"FIXED","discountValue":20000,"minOrderAmount":0,
                 "usageLimit":1,"perUserLimit":1,"status":"ACTIVE","movieIds":["%s"],"cinemaIds":["%s"],
                 "startsAt":"%s","endsAt":"%s"}
                """.formatted(own.movieId(),own.cinemaId(),Instant.now().minusSeconds(60),Instant.now().plusSeconds(172800)),200);
        UUID voucherId=UUID.fromString(voucher.path("id").asText());
        JsonNode hold=postJson("/api/seat-holds",customer.accessToken(),"voucher-hold","""
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(own.showtimeId(),own.showtimeSeatId()),201);
        JsonNode preview=postJson("/api/bookings/voucher-preview",customer.accessToken(),null,
                "{\"holdId\":\"%s\",\"voucherCode\":\"journey20\"}".formatted(hold.path("id").asText()),200);
        assertThat(preview.path("totalAmount").asLong()).isEqualTo(70000);
        assertThat(preview.path("discountAmount").asLong()).isEqualTo(20000);
        assertThat(getJson("/api/seat-holds/"+hold.path("id").asText(),customer.accessToken()).path("expiresAt").asText()).isEqualTo(hold.path("expiresAt").asText());
        assertThat(getJson("/api/admin/vouchers/"+voucherId,admin.accessToken()).path("usageCount").asInt()).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM voucher_redemptions",Long.class)).isZero();
        String checkout="{\"holdId\":\"%s\",\"voucherCode\":\"JOURNEY20\"}".formatted(hold.path("id").asText());
        JsonNode booking=postJson("/api/bookings/checkout",customer.accessToken(),"voucher-checkout",checkout,201);
        JsonNode replay=postJson("/api/bookings/checkout",customer.accessToken(),"voucher-checkout",checkout,201);
        assertThat(replay.path("id").asText()).isEqualTo(booking.path("id").asText());
        UUID bookingId=UUID.fromString(booking.path("id").asText());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM bookings",Long.class)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM voucher_redemptions WHERE booking_id=?",Long.class,bookingId)).isEqualTo(1);
        assertThat(getJson("/api/admin/vouchers/"+voucherId,admin.accessToken()).path("usageCount").asInt()).isEqualTo(1);
        JsonNode payment=createPayment(customer,booking);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM tickets WHERE booking_id=?",Long.class,bookingId)).isZero();
        assertVoucherTotals(manager,own,voucherId,0,0,0,1,0);
        String event=webhookPayload(payment.path("id").asText(),UUID.randomUUID().toString(),transaction(UUID.fromString(payment.path("id").asText())),70000);
        sendWebhook(event);sendWebhook(event);
        assertThat(getJson("/api/bookings/"+booking.path("bookingCode").asText(),customer.accessToken()).path("status").asText()).isEqualTo("PAID");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM tickets WHERE booking_id=? AND status='VALID'",Long.class,bookingId)).isEqualTo(1);
        assertVoucherTotals(manager,own,voucherId,1,70000,0,1,0);
        JsonNode refund=postJson("/api/bookings/"+bookingId+"/refunds",customer.accessToken(),"voucher-refund","",202);
        assertThat(postJson("/api/bookings/"+bookingId+"/refunds",customer.accessToken(),"voucher-refund","",202).path("id").asText()).isEqualTo(refund.path("id").asText());
        assertThat(getJson("/api/admin/vouchers/"+voucherId,admin.accessToken()).path("usageCount").asInt()).isZero();
        assertThat(refunds.processRequestedRefunds(Instant.now())).isEqualTo(1);
        assertThat(refunds.processRequestedRefunds(Instant.now())).isZero();
        assertThat(getJson("/api/refunds/"+refund.path("id").asText(),customer.accessToken()).path("status").asText()).isEqualTo("REFUNDED");
        assertVoucherTotals(manager,own,voucherId,1,70000,70000,1,1);
        assertThat(jdbcTemplate.queryForObject("SELECT discount_amount FROM bookings WHERE id=?",Long.class,bookingId)).isEqualTo(20000);
        assertThat(jdbcTemplate.queryForObject("SELECT restoration_reason FROM voucher_redemptions WHERE booking_id=?",String.class,bookingId)).isEqualTo("REFUND_REQUESTED");
        assertThat(jdbcTemplate.queryForObject("SELECT request_id FROM audit_logs WHERE action='VOUCHER_REDEEMED' AND entity_id=?",String.class,voucherId)).isEqualTo("voucher-checkout");
        assertThat(jdbcTemplate.queryForObject("SELECT request_id FROM audit_logs WHERE action='VOUCHER_QUOTA_RESTORED' AND entity_id=?",String.class,voucherId)).isEqualTo("voucher-refund");
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM tickets WHERE booking_id=?",String.class,bookingId)).isEqualTo("CANCELLED");
        String report=csv(reportRequest("/api/admin/reports/export",manager,own).param("report","VOUCHERS").param("voucherId",voucherId.toString()),"voucher-journey.csv");
        assertThat(report).contains("\"JOURNEY20\",1,1,20000,70000,70000,0,1,1\r\n").doesNotContain("usageCount","usageLimit","@example.test");
        String audit=csv(auditRequest("/api/admin/audit-logs/export",manager,own).param("entityId",voucherId.toString()),"audit-journey.csv");
        assertThat(audit).contains("VOUCHER_REDEEMED","VOUCHER_QUOTA_RESTORED",voucherId.toString()).doesNotContain("VOUCHER_CREATED","metadata","@example.test");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM audit_logs WHERE action IN ('REPORT_EXPORTED','AUDIT_EXPORTED') AND request_id='journey-export' AND metadata->>'status'='GENERATED'",Long.class)).isEqualTo(2);
        mockMvc.perform(auditRequest("/api/admin/audit-logs",manager,own).param("entityId",voucherId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(2));
        mockMvc.perform(auditRequest("/api/admin/audit-logs",admin.accessToken(),own).param("entityId",voucherId.toString()).param("action","VOUCHER_CREATED"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0)); // GLOBAL never appears in a cinema filter.
        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization",bearer(admin.accessToken())).param("from",Instant.now().minusSeconds(3600).toString()).param("to",Instant.now().plusSeconds(60).toString()).param("entityId",voucherId.toString()).param("action","VOUCHER_CREATED"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1));
        for(String path:List.of("/api/admin/reports/vouchers","/api/admin/reports/export"))
            mockMvc.perform(reportRequest(path,manager,other).param("report","VOUCHERS")).andExpect(status().isForbidden()).andExpect(header().doesNotExist("Content-Disposition"));
        for(String path:List.of("/api/admin/audit-logs","/api/admin/audit-logs/export"))
            mockMvc.perform(auditRequest(path,manager,other)).andExpect(status().isForbidden()).andExpect(header().doesNotExist("Content-Disposition"));
        UUID createdAudit=jdbcTemplate.queryForObject("SELECT id FROM audit_logs WHERE action='VOUCHER_CREATED' AND entity_id=?",UUID.class,voucherId);
        mockMvc.perform(get("/api/admin/audit-logs/"+createdAudit).header("Authorization",bearer(manager))).andExpect(status().isNotFound());
    }

    private void assertVoucherTotals(String manager,Fixture f,UUID voucher,long paid,long gross,long refunded,long redeemed,long restored) throws Exception {
        mockMvc.perform(reportRequest("/api/admin/reports/vouchers",manager,f).param("voucherId",voucher.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("totals.paidBookings").value(paid))
                .andExpect(jsonPath("totals.grossRevenue").value(gross)).andExpect(jsonPath("totals.refundedAmount").value(refunded))
                .andExpect(jsonPath("totals.netRevenue").value(gross-refunded)).andExpect(jsonPath("totals.discountGranted").value(paid*20000))
                .andExpect(jsonPath("totals.redemptions").value(redeemed)).andExpect(jsonPath("totals.restorations").value(restored));
    }
    private MockHttpServletRequestBuilder reportRequest(String path,String token,Fixture f) {
        LocalDate date=LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        return get(path).header("Authorization",bearer(token)).accept("text/csv","application/json")
                .param("from",date.minusDays(1).toString()).param("to",date.plusDays(1).toString())
                .param("cinemaId",f.cinemaId().toString()).param("movieId",f.movieId().toString());
    }
    private MockHttpServletRequestBuilder auditRequest(String path,String token,Fixture f) {
        return get(path).header("Authorization",bearer(token)).accept("text/csv","application/json")
                .param("from",Instant.now().minusSeconds(3600).toString()).param("to",Instant.now().plusSeconds(60).toString()).param("cinemaId",f.cinemaId().toString());
    }
    private String csv(MockHttpServletRequestBuilder request,String artifactName) throws Exception {
        byte[] data=mockMvc.perform(request.header("X-Request-Id","journey-export")).andExpect(status().isOk()).andExpect(header().exists("Content-Disposition"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(data).startsWith((byte)0xef,(byte)0xbb,(byte)0xbf);
        var output=java.nio.file.Path.of("target","acceptance");
        java.nio.file.Files.createDirectories(output);
        java.nio.file.Files.write(output.resolve(artifactName),data);
        return new String(data,StandardCharsets.UTF_8);
    }
    private Customer superAdmin() throws Exception {
        Customer customer=registerLoginAndRefresh("journey-admin");UUID id=UUID.fromString(customer.id());
        jdbcTemplate.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code='SUPER_ADMIN'",id);
        return new Customer(customer.id(),accessTokens.issue(id,Set.of("SUPER_ADMIN"),Instant.now()));
    }
    private Fixture adminFixture(Customer admin) throws Exception {
        UUID movie=UUID.fromString(postJson("/api/admin/movies",admin.accessToken(),null,"""
                {"title":"Journey Movie","durationMinutes":90,"ageRating":"P","releaseDate":"%s","status":"NOW_SHOWING"}
                """.formatted(LocalDate.now()),200).path("id").asText());
        UUID cinema=UUID.fromString(postJson("/api/admin/cinemas",admin.accessToken(),null,"""
                {"name":"Journey Cinema","address":"1 Test Street","city":"HCM","timezone":"Asia/Ho_Chi_Minh","status":"ACTIVE","manager":{"fullName":"Journey Manager","email":"journey-manager-%s@example.test","password":"journey-password-2026"}}
                """.formatted(UUID.randomUUID()),200).path("id").asText());
        JsonNode room=postJson("/api/admin/cinemas/"+cinema+"/auditoriums",admin.accessToken(),null,"""
                {"name":"Journey Room","screenFormat":"2D","cleanupMinutes":0,"status":"ACTIVE"}
                """,200);
        mockMvc.perform(put("/api/admin/auditoriums/"+room.path("id").asText()+"/seats").header("Authorization",bearer(admin.accessToken()))
                .contentType(MediaType.APPLICATION_JSON).content("[{\"rowLabel\":\"A\",\"seatNumber\":1,\"seatType\":\"STANDARD\",\"status\":\"ACTIVE\"}]"))
                .andExpect(status().isOk());
        JsonNode show=postJson("/api/admin/showtimes",admin.accessToken(),null,"""
                {"movieId":"%s","auditoriumId":"%s","startAt":"%s","priceOverrides":{"STANDARD":90000}}
                """.formatted(movie,room.path("id").asText(),Instant.now().plusSeconds(86400)),200);
        UUID showId=UUID.fromString(show.path("id").asText());
        JsonNode seats=getJson("/api/showtimes/"+showId+"/seats",admin.accessToken());
        return new Fixture(cinema,movie,showId,UUID.fromString(seats.path("seats").get(0).path("id").asText()));
    }

    @Test
    void customerLogsInRefreshesAndCompletesTheRevenueJourneyThroughTicketScan() throws Exception {
        Customer customer = registerLoginAndRefresh("journey-customer");
        Fixture fixture = fixture();

        mockMvc.perform(get("/api/showtimes")
                        .param("movieId", fixture.movieId().toString())
                        .param("cinemaId", fixture.cinemaId().toString())
                        .param("date", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(fixture.showtimeId().toString()));
        mockMvc.perform(get("/api/showtimes/{showtimeId}/seats", fixture.showtimeId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seats[0].id").value(fixture.showtimeSeatId().toString()))
                .andExpect(jsonPath("$.seats[0].status").value("AVAILABLE"));

        JsonNode hold = postJson("/api/seat-holds", customer.accessToken(), "hold-journey", """
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(fixture.showtimeId(), fixture.showtimeSeatId()), 201);
        JsonNode heldAgain = postJson("/api/seat-holds", customer.accessToken(), "hold-journey", """
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(fixture.showtimeId(), fixture.showtimeSeatId()), 201);
        assertThat(heldAgain.path("id").asText()).isEqualTo(hold.path("id").asText());

        JsonNode booking = postJson("/api/bookings/checkout", customer.accessToken(), "checkout-journey", """
                {"holdId":"%s"}
                """.formatted(hold.path("id").asText()), 201);
        JsonNode checkedOutAgain = postJson("/api/bookings/checkout", customer.accessToken(), "checkout-journey", """
                {"holdId":"%s"}
                """.formatted(hold.path("id").asText()), 201);
        assertThat(checkedOutAgain.path("id").asText()).isEqualTo(booking.path("id").asText());
        assertThat(booking.path("totalAmount").asLong()).isEqualTo(90_000L);

        JsonNode payment = postJson("/api/payments", customer.accessToken(), null, """
                {"bookingCode":"%s","provider":"sandbox"}
                """.formatted(booking.path("bookingCode").asText()), 201);
        JsonNode paymentReplay = postJson("/api/payments", customer.accessToken(), null, """
                {"bookingCode":"%s","provider":"sandbox"}
                """.formatted(booking.path("bookingCode").asText()), 201);
        assertThat(paymentReplay.path("id").asText()).isEqualTo(payment.path("id").asText());

        String paymentId = payment.path("id").asText();
        String simulationPath = "/api/payments/sandbox/" + paymentId + "/simulation";
        assertThat(payment.path("paymentUrl").asText()).endsWith("/payments/sandbox?paymentId=" + paymentId);
        assertThat(getJson(simulationPath, customer.accessToken()).path("status").asText()).isEqualTo("INITIATED");
        mockMvc.perform(post(simulationPath)).andExpect(status().isUnauthorized());
        Customer otherCustomer = registerLoginAndRefresh("journey-other");
        mockMvc.perform(post(simulationPath).header("Authorization", bearer(otherCustomer.accessToken())))
                .andExpect(status().isForbidden());

        String webhook = webhookPayload(paymentId, UUID.randomUUID().toString(),
                transaction(UUID.fromString(paymentId)), payment.path("amount").asLong());
        mockMvc.perform(post("/api/payments/sandbox/webhook")
                        .header("X-Payment-Signature", "invalid-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhook))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PAYMENT_SIGNATURE_INVALID"));

        JsonNode pendingStatus = getJson("/api/payments/" + paymentId + "/status", customer.accessToken());
        assertThat(pendingStatus.path("bookingStatus").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(pendingStatus.path("status").asText()).isEqualTo("INITIATED");
        JsonNode pendingBooking = getJson("/api/me/bookings", customer.accessToken()).get(0);
        assertThat(pendingBooking.path("ticketCode").asText("")).isEmpty();
        UUID bookingId = UUID.fromString(booking.path("id").asText());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM tickets WHERE booking_id=?", Long.class, bookingId)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM payment_events WHERE payment_id=?", Long.class,
                UUID.fromString(paymentId))).isZero();

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post(simulationPath).header("Authorization", bearer(customer.accessToken())))
                    .andExpect(status().isNoContent());
        }
        assertThat(getJson("/api/payments/" + paymentId + "/status", customer.accessToken()).path("status").asText())
                .isEqualTo("SUCCESS");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM payment_events WHERE payment_id=?", Long.class,
                UUID.fromString(paymentId))).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM tickets WHERE booking_id=?", Long.class, bookingId)).isEqualTo(1);

        mockMvc.perform(get("/api/bookings/{bookingCode}", booking.path("bookingCode").asText())
                        .header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
        JsonNode history = getJson("/api/me/bookings", customer.accessToken());
        String ticketCode = history.get(0).path("ticketCode").asText();
        JsonNode ticket = getJson("/api/tickets/" + ticketCode, customer.accessToken());
        String qrPayload = ticket.path("qrPayload").asText();
        assertThat(qrPayload).isNotBlank().isNotEqualTo(ticketCode);

        String staffToken = staffToken(fixture.cinemaId());
        String otherStaff = staffToken(fixture().cinemaId());
        String lookupPath = "/api/staff/tickets/lookup";
        String byBooking = "{\"code\":\"%s\"}".formatted(booking.path("bookingCode").asText());
        mockMvc.perform(post(lookupPath).contentType(MediaType.APPLICATION_JSON).content(byBooking))
                .andExpect(status().isUnauthorized());
        postJson(lookupPath, customer.accessToken(), null, byBooking, 403);
        postJson(lookupPath, otherStaff, null, byBooking, 403);
        JsonNode beforeShowtime = postJson(lookupPath, staffToken, null, byBooking, 200);
        assertThat(beforeShowtime.path("scannable").asBoolean()).isFalse();
        assertThat(beforeShowtime.path("ticketCode").asText()).isEqualTo(ticketCode);
        assertThat(beforeShowtime.has("qrPayload")).isFalse();
        assertThat(getJson("/api/staff/scans", staffToken).path("totalElements").asLong()).isZero();

        makeShowtimeScannable(fixture.showtimeId());
        String byTicket = "{\"code\":\"%s\"}".formatted(ticketCode);
        assertThat(postJson(lookupPath, staffToken, null, byTicket, 200).path("scannable").asBoolean()).isTrue();
        assertThat(postJson(lookupPath, staffToken, null, byTicket, 200).path("status").asText()).isEqualTo("VALID");
        JsonNode firstScan = postJson("/api/tickets/validate", staffToken, null,
                "{\"code\":\"%s\"}".formatted(qrPayload), 200);
        JsonNode replayScan = postJson("/api/tickets/validate", staffToken, null,
                "{\"code\":\"%s\"}".formatted(qrPayload), 200);
        assertThat(firstScan.path("result").asText()).isEqualTo("VALID");
        assertThat(replayScan.path("result").asText()).isEqualTo("USED");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT count(*) FROM ticket_scan_logs scan
                JOIN tickets ticket ON ticket.id=scan.ticket_id
                WHERE ticket.ticket_code=?
                """, Integer.class, ticketCode))
                .isEqualTo(1);
        var scanPage = getJson("/api/staff/scans", staffToken);
        assertThat(scanPage.path("totalElements").asLong()).isEqualTo(1);
        assertThat(scanPage.path("content").get(0).path("ticketCode").asText()).isEqualTo(ticketCode);
        assertThat(scanPage.path("content").get(0).path("scannerName").asText()).isNotBlank();
        assertThat(scanPage.path("content").get(0).path("result").asText()).isEqualTo("VALID");
        assertThat(getJson("/api/staff/scans", otherStaff).path("totalElements").asLong()).isZero();
        assertThat(getJson("/api/staff/scans?page=1&size=1", staffToken).path("content").isEmpty()).isTrue();
        var yesterday = LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).minusDays(1);
        assertThat(getJson("/api/staff/scans?from=" + yesterday + "&to=" + yesterday, staffToken)
                .path("totalElements").asLong()).isZero();
        mockMvc.perform(get("/api/staff/scans").header("Authorization", bearer(customer.accessToken())))
                .andExpect(status().isForbidden());
        JsonNode afterScan = postJson(lookupPath, staffToken, null, byBooking, 200);
        assertThat(afterScan.path("status").asText()).isEqualTo("USED");
        assertThat(afterScan.path("scannable").asBoolean()).isFalse();
    }

    @Test
    void preservesRevenueIntegrityForConflictExpiryLatePaymentRefundAndShowtimeCancellation() throws Exception {
        Customer owner = registerLoginAndRefresh("failure-owner");
        Customer otherCustomer = registerLoginAndRefresh("failure-other");
        Fixture conflictFixture = fixture();
        JsonNode firstHold = postJson("/api/seat-holds", owner.accessToken(), "conflict-owner", """
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(conflictFixture.showtimeId(), conflictFixture.showtimeSeatId()), 201);
        mockMvc.perform(post("/api/seat-holds")
                        .header("Authorization", bearer(otherCustomer.accessToken()))
                        .header("Idempotency-Key", "conflict-other")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                                """.formatted(conflictFixture.showtimeId(), conflictFixture.showtimeSeatId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SEAT_UNAVAILABLE"));

        expireHold(UUID.fromString(firstHold.path("id").asText()));
        assertThat(seatHolds.expireDueHolds(Instant.now())).isEqualTo(1);
        JsonNode secondHold = postJson("/api/seat-holds", otherCustomer.accessToken(), "expired-seat-retry", """
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(conflictFixture.showtimeId(), conflictFixture.showtimeSeatId()), 201);
        JsonNode lateBooking = checkout(otherCustomer, secondHold, "late-payment");
        JsonNode latePayment = createPayment(otherCustomer, lateBooking);
        expirePayment(UUID.fromString(lateBooking.path("id").asText()), UUID.fromString(latePayment.path("id").asText()));
        mockMvc.perform(post("/api/payments/sandbox/{paymentId}/simulation", latePayment.path("id").asText())
                        .header("Authorization", bearer(otherCustomer.accessToken())))
                .andExpect(status().isGone());
        assertThat(payments.expireDuePayments(Instant.now())).isEqualTo(1);
        sendWebhook(webhookPayload(latePayment.path("id").asText(), UUID.randomUUID().toString(),
                transaction(UUID.fromString(latePayment.path("id").asText())), latePayment.path("amount").asLong()));
        mockMvc.perform(get("/api/payments/{paymentId}/status", latePayment.path("id").asText())
                        .header("Authorization", bearer(otherCustomer.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("PAYMENT_REVIEW"));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM tickets WHERE booking_id=?", Integer.class,
                UUID.fromString(lateBooking.path("id").asText()))).isZero();
        // A verified late receipt remains a financial fact, never a valid ticket or occupied seat.
        mockMvc.perform(reportRequest("/api/admin/reports/breakdown",managerToken(conflictFixture.cinemaId()),conflictFixture))
                .andExpect(status().isOk()).andExpect(jsonPath("totals.grossRevenue").value(90000))
                .andExpect(jsonPath("totals.bookings").value(1)).andExpect(jsonPath("totals.seatsSold").value(1))
                .andExpect(jsonPath("totals.soldSeats").value(0));

        Fixture refundFixture = fixture();
        JsonNode refundableBooking = paidBooking(owner, refundFixture, "customer-refund");
        JsonNode refund = postJson("/api/bookings/%s/refunds".formatted(refundableBooking.path("id").asText()),
                owner.accessToken(), "customer-refund", "", 202);
        JsonNode refundReplay = postJson("/api/bookings/%s/refunds".formatted(refundableBooking.path("id").asText()),
                owner.accessToken(), "customer-refund", "", 202);
        assertThat(refundReplay.path("id").asText()).isEqualTo(refund.path("id").asText());
        assertThat(refund.path("amount").asLong()).isEqualTo(90_000L);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM tickets WHERE booking_id=?", String.class,
                UUID.fromString(refundableBooking.path("id").asText()))).isEqualTo("CANCELLED");
        assertThat(refunds.processRequestedRefunds(Instant.now())).isEqualTo(1);
        mockMvc.perform(get("/api/refunds/{refundId}", refund.path("id").asText())
                        .header("Authorization", bearer(owner.accessToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REFUNDED"));

        Fixture cancelledFixture = fixture();
        JsonNode cancelledBooking = paidBooking(owner, cancelledFixture, "showtime-cancel");
        mockMvc.perform(delete("/api/admin/showtimes/{showtimeId}", cancelledFixture.showtimeId())
                        .header("Authorization", bearer(managerToken(cancelledFixture.cinemaId()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM outbox_events WHERE event_type='refund.showtime_cancellation_requested' AND aggregate_id=?",
                Integer.class, cancelledFixture.showtimeId())).isEqualTo(1);
        refunds.processShowtimeCancellation(cancelledFixture.showtimeId(), Instant.now());
        assertThat(refunds.processRequestedRefunds(Instant.now())).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM bookings WHERE id=?", String.class,
                UUID.fromString(cancelledBooking.path("id").asText()))).isEqualTo("REFUNDED");
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM tickets WHERE booking_id=?", String.class,
                UUID.fromString(cancelledBooking.path("id").asText()))).isEqualTo("CANCELLED");
    }

    private Customer registerLoginAndRefresh(String prefix) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@example.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"E2E Customer","email":"%s","password":"a-secure-password"}
                                """.formatted(email)))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"a-secure-password"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie = login.getResponse().getCookie("lak_refresh_token");
        Cookie csrfCookie = login.getResponse().getCookie("lak_csrf_token");
        assertThat(refreshCookie).isNotNull();
        assertThat(csrfCookie).isNotNull();
        MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie, csrfCookie)
                        .header("X-CSRF-Token", csrfCookie.getValue()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode session = objectMapper.readTree(refreshed.getResponse().getContentAsString());
        return new Customer(session.path("user").path("id").asText(), session.path("accessToken").asText());
    }

    private JsonNode paidBooking(Customer customer, Fixture fixture, String key) throws Exception {
        JsonNode hold = postJson("/api/seat-holds", customer.accessToken(), "hold-" + key, """
                {"showtimeId":"%s","showtimeSeatIds":["%s"]}
                """.formatted(fixture.showtimeId(), fixture.showtimeSeatId()), 201);
        JsonNode booking = checkout(customer, hold, key);
        JsonNode payment = createPayment(customer, booking);
        sendWebhook(webhookPayload(payment.path("id").asText(), UUID.randomUUID().toString(),
                transaction(UUID.fromString(payment.path("id").asText())), payment.path("amount").asLong()));
        return booking;
    }

    private JsonNode checkout(Customer customer, JsonNode hold, String key) throws Exception {
        return postJson("/api/bookings/checkout", customer.accessToken(), "checkout-" + key,
                "{\"holdId\":\"%s\"}".formatted(hold.path("id").asText()), 201);
    }

    private JsonNode createPayment(Customer customer, JsonNode booking) throws Exception {
        return postJson("/api/payments", customer.accessToken(), null,
                "{\"bookingCode\":\"%s\",\"provider\":\"sandbox\"}".formatted(booking.path("bookingCode").asText()), 201);
    }

    private JsonNode postJson(String path, String token, String idempotencyKey, String body, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Request-Id", idempotencyKey == null ? "journey-request" : idempotencyKey)
                .content(body);
        if (token != null) request.header("Authorization", bearer(token));
        if (idempotencyKey != null) request.header("Idempotency-Key", idempotencyKey);
        MvcResult result = mockMvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        String responseBody = result.getResponse().getContentAsString();
        return responseBody.isBlank() ? objectMapper.createObjectNode() : objectMapper.readTree(responseBody);
    }

    private JsonNode getJson(String path, String token) throws Exception {
        MvcResult result = mockMvc.perform(get(path).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void sendWebhook(String payload) throws Exception {
        mockMvc.perform(post("/api/payments/sandbox/webhook")
                        .header("X-Payment-Signature", sign(payload))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isNoContent());
    }

    private Fixture fixture() {
        UUID cinemaId = UUID.randomUUID();
        UUID auditoriumId = UUID.randomUUID();
        UUID movieId = UUID.randomUUID();
        UUID showtimeId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID showtimeSeatId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        Instant startAt = Instant.now().plusSeconds(86_400);
        jdbcTemplate.update("INSERT INTO cinemas (id,name,address,city,timezone,status,created_at,updated_at) VALUES (?,?,?,?,?,'ACTIVE',?,?)",
                cinemaId, "E2E Cinema " + cinemaId, "1 Test Street", "HCM", "Asia/Ho_Chi_Minh", now, now);
        jdbcTemplate.update("INSERT INTO auditoriums (id,cinema_id,name,screen_format,cleanup_minutes,status,created_at,updated_at) VALUES (?,?,?,'2D',0,'ACTIVE',?,?)",
                auditoriumId, cinemaId, "E2E Room", now, now);
        jdbcTemplate.update("INSERT INTO seats (id,auditorium_id,row_label,seat_number,seat_type,status,created_at,updated_at) VALUES (?,?, 'A',1,'STANDARD','ACTIVE',?,?)",
                seatId, auditoriumId, now, now);
        jdbcTemplate.update("INSERT INTO movies (id,title,duration_minutes,age_rating,release_date,status,created_at,updated_at) VALUES (?,?,90,'P',?,'NOW_SHOWING',?,?)",
                movieId, "E2E Movie " + movieId, LocalDate.now(), now, now);
        jdbcTemplate.update("INSERT INTO showtimes (id,movie_id,auditorium_id,start_at,end_at,sales_close_at,status,created_at,updated_at) VALUES (?,?,?,?,?,?,'SCHEDULED',?,?)",
                showtimeId, movieId, auditoriumId, atUtc(startAt), atUtc(startAt.plusSeconds(5_400)), atUtc(startAt.minusSeconds(300)), now, now);
        jdbcTemplate.update("INSERT INTO showtime_seats (id,showtime_id,seat_id,status,created_at,updated_at) VALUES (?,?,?,'AVAILABLE',?,?)",
                showtimeSeatId, showtimeId, seatId, now, now);
        jdbcTemplate.update("INSERT INTO showtime_prices (id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES (?,?, 'STANDARD',90000,'SYSTEM_PROFILE',?,?)",
                UUID.randomUUID(), showtimeId, now, now);
        return new Fixture(cinemaId, movieId, showtimeId, showtimeSeatId);
    }

    private void expireHold(UUID holdId) {
        OffsetDateTime expired = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(1);
        jdbcTemplate.update("UPDATE seat_holds SET created_at=?,expires_at=?,updated_at=? WHERE id=?",
                expired.minusMinutes(5), expired, expired, holdId);
    }

    private void expirePayment(UUID bookingId, UUID paymentId) {
        OffsetDateTime expired = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(1);
        jdbcTemplate.update("UPDATE bookings SET payment_deadline=?,hard_deadline=?,updated_at=? WHERE id=?",
                expired.minusMinutes(2), expired, expired, bookingId);
        jdbcTemplate.update("UPDATE payments SET expires_at=?,updated_at=? WHERE id=?", expired, expired, paymentId);
    }

    private void makeShowtimeScannable(UUID showtimeId) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbcTemplate.update("UPDATE showtimes SET start_at=?,end_at=?,sales_close_at=?,updated_at=? WHERE id=?",
                now.minusMinutes(10), now.plusHours(1), now.minusMinutes(15), now, showtimeId);
    }

    private String staffToken(UUID cinemaId) {
        return scopedStaffToken(cinemaId, "TICKET_STAFF", TICKET_STAFF_ROLE_ID);
    }

    private String managerToken(UUID cinemaId) {
        var designated=jdbcTemplate.queryForList("SELECT user_id FROM cinema_managers WHERE cinema_id=?",UUID.class,cinemaId);
        if(!designated.isEmpty()) return accessTokens.issue(designated.getFirst(),Set.of("CINEMA_MANAGER"),Instant.now());
        return scopedStaffToken(cinemaId, "CINEMA_MANAGER", UUID.fromString("00000000-0000-0000-0000-000000000103"));
    }

    private String scopedStaffToken(UUID cinemaId, String role, UUID roleId) {
        UUID userId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbcTemplate.update("INSERT INTO users (id,email,password_hash,full_name,status,created_at,updated_at) VALUES (?,?,?,'E2E Staff','ACTIVE',?,?)",
                userId, role.toLowerCase() + "-" + userId + "@example.test", "not-used", now, now);
        jdbcTemplate.update("INSERT INTO user_roles (user_id,role_id,assigned_at) VALUES (?,?,?)", userId, roleId, now);
        jdbcTemplate.update("INSERT INTO staff_cinema_assignments (user_id,cinema_id,assigned_at) VALUES (?,?,?)", userId, cinemaId, now);
        if("CINEMA_MANAGER".equals(role)) jdbcTemplate.update("INSERT INTO cinema_managers(cinema_id,user_id,assigned_at) VALUES(?,?,?)",cinemaId,userId,now);
        return accessTokens.issue(userId, Set.of(role), Instant.now());
    }

    private String transaction(UUID paymentId) {
        return jdbcTemplate.queryForObject("SELECT provider_transaction_id FROM payments WHERE id=?", String.class, paymentId);
    }

    private String webhookPayload(String paymentId, String eventId, String transactionId, long amount) {
        return """
                {"paymentId":"%s","eventId":"%s","transactionId":"%s","amount":%d,"currency":"VND","status":"SUCCESS","paidAt":"%s"}
                """.formatted(paymentId, eventId, transactionId, amount, Instant.now());
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SANDBOX_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return java.util.HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        }
        catch (java.security.GeneralSecurityException exception) {
            throw new AssertionError(exception);
        }
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private OffsetDateTime atUtc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record Customer(String id, String accessToken) { }
    private record Fixture(UUID cinemaId, UUID movieId, UUID showtimeId, UUID showtimeSeatId) { }
}
