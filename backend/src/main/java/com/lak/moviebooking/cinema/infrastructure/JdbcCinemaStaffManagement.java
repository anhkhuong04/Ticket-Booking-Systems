package com.lak.moviebooking.cinema.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.cinema.application.*;
import com.lak.moviebooking.common.application.error.ApplicationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcCinemaStaffManagement implements CinemaStaffManagement {
    private static final Set<String> POSITIONS=Set.of("BOX_OFFICE","TICKET_ATTENDANT","PROJECTIONIST","CUSTOMER_SERVICE");
    private final JdbcTemplate jdbc;
    private final AuditLogWriter audit;
    private final Clock clock;
    JdbcCinemaStaffManagement(JdbcTemplate jdbc,AuditLogWriter audit,Clock clock){this.jdbc=jdbc;this.audit=audit;this.clock=clock;}
    @Override @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public CinemaStaffPage search(UUID cinema,String q,String status,String position,int page,int size) {
        if(page<0||page>1_000_000||size<1||size>100||(q!=null&&q.length()>150))throw new IllegalArgumentException("Invalid staff search");
        ensureCinema(cinema);
        String where=" WHERE cinema_id=? AND (CAST(? AS text) IS NULL OR full_name ILIKE ? OR employee_code ILIKE ?) AND (CAST(? AS text) IS NULL OR status=?) AND (CAST(? AS text) IS NULL OR position=?)";
        Object[] args={cinema,blank(q),"%"+(q==null?"":q.trim())+"%","%"+(q==null?"":q.trim())+"%",status,status,position,position};
        long total=jdbc.queryForObject("SELECT count(*) FROM cinema_staff"+where,Long.class,args);
        var paged=new java.util.ArrayList<>(Arrays.asList(args));paged.add(size);paged.add((long)page*size);
        return new CinemaStaffPage(jdbc.query("SELECT * FROM cinema_staff"+where+" ORDER BY employee_code,id LIMIT ? OFFSET ?",this::view,paged.toArray()),page,size,total,Math.toIntExact((total+size-1)/size));
    }
    @Override @Transactional public CinemaStaffView create(UUID actor,UUID cinema,CinemaStaffCommand command) {
        validate(command); ensureCinema(cinema);
        UUID id=UUID.randomUUID();
        try {jdbc.update("INSERT INTO cinema_staff(id,cinema_id,employee_code,full_name,position,status,joined_on,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?,?)",id,cinema,command.employeeCode().trim(),command.fullName().trim(),command.position(),command.status(),command.joinedOn(),now(),now());}
        catch(DataIntegrityViolationException conflict){throw ApplicationException.conflict("STAFF_CODE_EXISTS","Employee code is already in use");}
        audit.recordScoped(actor,"CINEMA_STAFF_CREATED","cinema_staff",id,cinema,Map.of("status",command.status(),"version","0"));
        return find(cinema,id);
    }
    @Override @Transactional public CinemaStaffView update(UUID actor,UUID cinema,UUID id,CinemaStaffCommand command) {
        validate(command); CinemaStaffView before=find(cinema,id);
        if(!before.employeeCode().equals(command.employeeCode().trim()))throw ApplicationException.businessRule("STAFF_CODE_IMMUTABLE","Employee code cannot change");
        int updated=jdbc.update("UPDATE cinema_staff SET full_name=?,position=?,status=?,joined_on=?,version=version+1,updated_at=? WHERE id=? AND cinema_id=? AND version=?",command.fullName().trim(),command.position(),command.status(),command.joinedOn(),now(),id,cinema,command.version());
        if(updated!=1)throw ApplicationException.conflict("STAFF_VERSION_CONFLICT","Staff record changed; reload before saving");
        audit.recordScoped(actor,"CINEMA_STAFF_UPDATED","cinema_staff",id,cinema,Map.of("beforeStatus",before.status(),"afterStatus",command.status(),"version",Long.toString(command.version()+1)));
        return find(cinema,id);
    }
    private CinemaStaffView find(UUID cinema,UUID id){return jdbc.query("SELECT * FROM cinema_staff WHERE cinema_id=? AND id=?",this::view,cinema,id).stream().findFirst().orElseThrow(()->ApplicationException.notFound("STAFF_NOT_FOUND","Staff record was not found"));}
    private void validate(CinemaStaffCommand c){if(c==null||c.employeeCode()==null||!c.employeeCode().trim().matches("[A-Za-z0-9][A-Za-z0-9-]{2,79}")||c.fullName()==null||c.fullName().isBlank()||c.fullName().trim().length()>150||c.position()==null||!POSITIONS.contains(c.position())||c.status()==null||!Set.of("ACTIVE","INACTIVE").contains(c.status())||c.joinedOn()==null||c.version()<0)throw ApplicationException.businessRule("INVALID_CINEMA_STAFF","Staff record is invalid");}
    private void ensureCinema(UUID id){if(!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM cinemas WHERE id=?)",Boolean.class,id)))throw ApplicationException.notFound("CINEMA_NOT_FOUND","Cinema was not found");}
    private CinemaStaffView view(ResultSet r,int n)throws SQLException{return new CinemaStaffView(r.getObject("id",UUID.class),r.getObject("cinema_id",UUID.class),r.getString("employee_code"),r.getString("full_name"),r.getString("position"),r.getString("status"),r.getObject("joined_on",LocalDate.class),r.getLong("version"));}
    private String blank(String s){return s==null||s.isBlank()?null:s.trim();}
    private OffsetDateTime now(){return clock.instant().atOffset(ZoneOffset.UTC);}
}
