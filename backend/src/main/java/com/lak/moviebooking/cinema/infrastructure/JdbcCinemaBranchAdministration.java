package com.lak.moviebooking.cinema.infrastructure;

import java.util.UUID;
import com.lak.moviebooking.cinema.application.*;
import com.lak.moviebooking.identity.application.*;
import com.lak.moviebooking.common.application.error.ApplicationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcCinemaBranchAdministration implements CinemaBranchAdministration {
    private final JdbcTemplate jdbc;
    private final CinemaAdministration cinemas;
    private final BranchManagers managers;
    JdbcCinemaBranchAdministration(JdbcTemplate jdbc,CinemaAdministration cinemas,BranchManagers managers) {
        this.jdbc=jdbc;this.cinemas=cinemas;this.managers=managers;
    }
    @Override @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CinemaBranchView find(UUID id) {
        CinemaDetail cinema=detail(id);
        return new CinemaBranchView(cinema,cinemas.auditoriums(id),jdbc.queryForObject("SELECT count(*) FROM seats s JOIN auditoriums a ON a.id=s.auditorium_id WHERE a.cinema_id=?",Long.class,id),
                staffCount(id,"ACTIVE"),staffCount(id,"INACTIVE"),managers.find(id).orElse(null));
    }
    @Override @Transactional public CinemaDetail create(UUID actorId,CinemaWriteCommand command,BranchManagerCommand manager) {
        CinemaDetail cinema=cinemas.createCinema(actorId,command);
        managers.create(actorId,cinema.id(),manager);
        return cinema;
    }
    @Override @Transactional public CinemaDetail update(UUID actorId,UUID id,CinemaWriteCommand command) {
        lock(id);
        if("ACTIVE".equals(command.status()) && managers.find(id).isEmpty()) {
            throw ApplicationException.businessRule("BRANCH_MANAGER_REQUIRED","Assign a manager before activating this branch");
        }
        return cinemas.updateCinema(actorId,id,command);
    }
    @Override @Transactional public BranchManagerView createManager(UUID actorId,UUID id,BranchManagerCommand manager) {
        lock(id); return managers.create(actorId,id,manager);
    }
    private long staffCount(UUID id,String status){return jdbc.queryForObject("SELECT count(*) FROM cinema_staff WHERE cinema_id=? AND status=?",Long.class,id,status);}
    private void lock(UUID id){if(jdbc.queryForList("SELECT id FROM cinemas WHERE id=? FOR UPDATE",UUID.class,id).isEmpty())throw missing();}
    private CinemaDetail detail(UUID id){return jdbc.query("SELECT id,name,address,city,timezone,status FROM cinemas WHERE id=?",(r,n)->new CinemaDetail(id,r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6)),id).stream().findFirst().orElseThrow(this::missing);}
    private ApplicationException missing(){return ApplicationException.notFound("CINEMA_NOT_FOUND","Cinema was not found");}
}
