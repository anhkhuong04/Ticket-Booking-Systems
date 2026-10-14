package com.lak.moviebooking.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.identity.application.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcBranchManagers implements BranchManagers {
    private final JdbcTemplate jdbc;
    private final PasswordHasher passwords;
    private final AuditLogWriter audit;
    private final Clock clock;
    JdbcBranchManagers(JdbcTemplate jdbc, PasswordHasher passwords, AuditLogWriter audit, Clock clock) {
        this.jdbc=jdbc; this.passwords=passwords; this.audit=audit; this.clock=clock;
    }
    @Override public Optional<BranchManagerView> find(UUID cinemaId) {
        return jdbc.query("SELECT u.id,u.full_name,u.email,u.status FROM cinema_managers m JOIN users u ON u.id=m.user_id WHERE m.cinema_id=?",
                (r,n)->new BranchManagerView(r.getObject(1,UUID.class),r.getString(2),r.getString(3),r.getString(4)),cinemaId).stream().findFirst();
    }
    @Override @Transactional public BranchManagerView create(UUID actorId, UUID cinemaId, BranchManagerCommand command) {
        if(command==null || command.fullName()==null || command.fullName().isBlank() || command.fullName().trim().length()>150
                || command.email()==null || !command.email().trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || command.email().length()>320
                || command.password()==null || command.password().length()<12 || command.password().getBytes(StandardCharsets.UTF_8).length>72) {
            throw ApplicationException.businessRule("INVALID_BRANCH_MANAGER","Manager identity is invalid");
        }
        // Serializes competing provisioning, including the existing registry/scope triggers.
        if(jdbc.queryForList("SELECT id FROM cinemas WHERE id=? FOR UPDATE",UUID.class,cinemaId).isEmpty()) {
            throw ApplicationException.notFound("CINEMA_NOT_FOUND","Cinema was not found");
        }
        if(find(cinemaId).isPresent())throw ApplicationException.conflict("BRANCH_MANAGER_EXISTS","Cinema already has a manager");
        UUID id=UUID.randomUUID(); OffsetDateTime now=clock.instant().atOffset(ZoneOffset.UTC);
        String email=command.email().trim().toLowerCase(Locale.ROOT);
        try {
            jdbc.update("INSERT INTO users(id,email,password_hash,full_name,status,created_at,updated_at) VALUES(?,?,?,?,'ACTIVE',?,?)",
                    id,email,passwords.hash(command.password()),command.fullName().trim(),now,now);
            jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,? FROM roles WHERE code='CINEMA_MANAGER'",id,now);
            jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,?)",id,cinemaId,now);
            jdbc.update("INSERT INTO cinema_managers(cinema_id,user_id,assigned_at) VALUES(?,?,?)",cinemaId,id,now);
        } catch(DataIntegrityViolationException conflict) {
            throw ApplicationException.conflict("BRANCH_MANAGER_CONFLICT","Manager identity or branch assignment is already in use");
        }
        audit.recordScoped(actorId,"BRANCH_MANAGER_CREATED","user",id,cinemaId,Map.of("status","ACTIVE"));
        return find(cinemaId).orElseThrow();
    }
}
