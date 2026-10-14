package com.lak.moviebooking.cinema.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.identity.application.IdentityAuthenticationService;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

@AutoConfigureMockMvc
class CinemaBranchStaffIT extends SeatHoldManagementIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired AccessTokenIssuer tokens;
    @Autowired IdentityAuthenticationService authentication;
    private final JsonMapper json=JsonMapper.builder().build();
    private String actor(UUID id,String role) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
    @Test void createsCinemaAndExactlyOneScopedLoginAtomically() throws Exception {
        var f=fixture();String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        String response=mvc.perform(post("/api/admin/cinemas").header("Authorization","Bearer "+admin).contentType("application/json").content(cinema("new-manager@example.test")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE")).andReturn().getResponse().getContentAsString();
        UUID id=UUID.fromString(json.readTree(response).get("id").asString());
        mvc.perform(get("/api/admin/cinemas/{id}/branch",id).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.manager.email").value("new-manager@example.test"));
        var manager=authentication.login("new-manager@example.test","initial-password-2026").session().user();
        assertThat(manager.roles()).containsExactly("CINEMA_MANAGER");
        assertThat(jdbc.queryForList("SELECT cinema_id FROM staff_cinema_assignments WHERE user_id=?",UUID.class,manager.id())).containsExactly(id);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinema_managers WHERE cinema_id=?",Integer.class,id)).isEqualTo(1);
        assertThat(response).doesNotContain("password", "initial-password", "password_hash");
        mvc.perform(post("/api/admin/cinemas/{id}/manager",id).header("Authorization","Bearer "+admin).contentType("application/json").content(json.writeValueAsString(Map.of("fullName","Second Manager","email","second-manager@example.test","password","initial-password-2026"))))
                .andExpect(status().isConflict());
    }
    @Test void rollsBackCinemaAndAuditOnEmailConflictAndRequiresManager() throws Exception {
        var f=fixture();String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        String email=jdbc.queryForObject("SELECT email FROM users WHERE id=?",String.class,f.secondUserId());
        int before=jdbc.queryForObject("SELECT count(*) FROM cinemas",Integer.class);
        mvc.perform(post("/api/admin/cinemas").header("Authorization","Bearer "+admin).contentType("application/json").content(cinema(email))).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cinemas",Integer.class)).isEqualTo(before);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='CINEMA_CREATED'",Integer.class)).isZero();
        mvc.perform(post("/api/admin/cinemas").header("Authorization","Bearer "+admin).contentType("application/json").content("{\"name\":\"Missing manager\",\"address\":\"Test\",\"city\":\"Test\",\"timezone\":\"Asia/Ho_Chi_Minh\",\"status\":\"ACTIVE\"}"))
                .andExpect(status().isBadRequest());
    }
    @Test void managesStaffWithoutAccountsWithScopeVersionAndPrivateAudit() throws Exception {
        var f=fixture();var cross=fixture();UUID cinema=cinema(f.showtimeId());
        String manager=actor(f.firstUserId(),"CINEMA_MANAGER");
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",f.firstUserId(),cinema);
        int users=jdbc.queryForObject("SELECT count(*) FROM users",Integer.class);
        String response=mvc.perform(post("/api/admin/cinemas/{id}/staff",cinema).header("Authorization","Bearer "+manager).contentType("application/json").content(staff("ACTIVE",0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0)).andReturn().getResponse().getContentAsString();
        String id=json.readTree(response).get("id").asString();
        mvc.perform(get("/api/admin/cinemas/{id}/staff",cinema).header("Authorization","Bearer "+manager).param("q","Test Staff")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/admin/cinemas/{id}/staff",cinema(cross.showtimeId())).header("Authorization","Bearer "+manager)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/cinemas/{cinema}/staff/{id}",cinema,id).header("Authorization","Bearer "+manager).contentType("application/json").content(staff("INACTIVE",0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mvc.perform(put("/api/admin/cinemas/{cinema}/staff/{id}",cinema,id).header("Authorization","Bearer "+manager).contentType("application/json").content(staff("ACTIVE",0))).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users",Integer.class)).isEqualTo(users);
        assertThat(jdbc.queryForList("SELECT metadata::text FROM audit_logs WHERE entity_type='cinema_staff'",String.class))
                .allSatisfy(metadata->assertThat(metadata).doesNotContain("Test Staff", "email", "password"));
    }
    @Test void exposesLayoutRestrictionAndPreservesExistingSnapshots() throws Exception {
        var f=fixture();String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        UUID room=jdbc.queryForObject("SELECT auditorium_id FROM showtimes WHERE id=?",UUID.class,f.showtimeId());
        mvc.perform(get("/api/admin/auditoriums/{id}/layout",room).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.mutable").value(false)).andExpect(jsonPath("$.seats.length()").value(3));
        mvc.perform(put("/api/admin/auditoriums/{id}/seats",room).header("Authorization","Bearer "+admin).contentType("application/json").content("[]"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("LAYOUT_LOCKED_BY_SHOWTIME"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM showtime_seats WHERE showtime_id=?",Integer.class,f.showtimeId())).isEqualTo(3);
    }
    private String cinema(String email){return json.writeValueAsString(Map.of("name","Test Branch","address","Test Address","city","Test City","timezone","Asia/Ho_Chi_Minh","status","ACTIVE","manager",Map.of("fullName","New Manager","email",email,"password","initial-password-2026")));}
    private String staff(String status,long version){return json.writeValueAsString(Map.of("employeeCode","TEST-EMPLOYEE-1","fullName","Test Staff Person","position","BOX_OFFICE","status",status,"joinedOn","2026-01-01","version",version));}
    private UUID cinema(UUID showtime){return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?",UUID.class,showtime);}
}
