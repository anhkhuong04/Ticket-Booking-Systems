package com.lak.moviebooking.cinema.infrastructure;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HashMap;
import com.lak.moviebooking.cinema.application.CinemaReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcCinemaReportingQuery implements CinemaReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcCinemaReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    private void limit(int size) { if(size<1 || size>500) throw new IllegalArgumentException("Invalid reporting batch"); }
    @Override public List<CinemaFact> batch(UUID only, Set<UUID> scope, boolean all, UUID after, boolean desc, int size) {
        limit(size); if(!all && scope.isEmpty()) return List.of();
        var args=new MapSqlParameterSource("limit",size);String where="TRUE";
        if(!all) { where+=" AND id IN (:scope)";args.addValue("scope",scope); }
        if(only!=null) { where+=" AND id=:only";args.addValue("only",only); }
        if(after!=null) { where+=" AND id"+(desc?"<":">")+":after";args.addValue("after",after); }
        return jdbc.query("SELECT id,name FROM cinemas WHERE "+where+" ORDER BY id "+(desc?"DESC":"ASC")+" LIMIT :limit",args,(r,n)->new CinemaFact(r.getObject("id",UUID.class),r.getString("name")));
    }
    @Override public List<UUID> auditoriumIds(UUID cinema, UUID after, int size) {
        limit(size); var args=new MapSqlParameterSource("cinema",cinema).addValue("limit",size);String cursor="";
        if(after!=null) { cursor=" AND id>:after";args.addValue("after",after); }
        return jdbc.queryForList("SELECT id FROM auditoriums WHERE cinema_id=:cinema"+cursor+" ORDER BY id LIMIT :limit",args,UUID.class);
    }
    @Override public Map<UUID, AuditoriumFact> auditoriums(Set<UUID> ids) {
        if(ids.isEmpty()) return Map.of();if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");
        Map<UUID, AuditoriumFact> result=new HashMap<>();
        jdbc.query("SELECT a.id,a.cinema_id,c.name FROM auditoriums a JOIN cinemas c ON c.id=a.cinema_id WHERE a.id IN (:ids)",Map.of("ids",ids),(r)->{ var id=r.getObject("id",UUID.class);result.put(id,new AuditoriumFact(id,r.getObject("cinema_id",UUID.class),r.getString("name"))); });
        return Map.copyOf(result);
    }
}
