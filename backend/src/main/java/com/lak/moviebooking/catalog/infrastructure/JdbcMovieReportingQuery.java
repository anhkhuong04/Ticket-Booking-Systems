package com.lak.moviebooking.catalog.infrastructure;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.catalog.application.MovieReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcMovieReportingQuery implements MovieReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcMovieReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    @Override public List<MovieFact> batch(UUID only, UUID after, boolean desc, int limit) {
        if(limit<1 || limit>500) throw new IllegalArgumentException("Invalid reporting batch");
        var args=new MapSqlParameterSource("limit",limit);String where="TRUE";
        if(only!=null) { where+=" AND id=:only";args.addValue("only",only); }
        if(after!=null) { where+=" AND id"+(desc?"<":">")+":after";args.addValue("after",after); }
        return jdbc.query("SELECT id,title FROM movies WHERE "+where+" ORDER BY id "+(desc?"DESC":"ASC")+" LIMIT :limit",args,(r,n)->new MovieFact(r.getObject("id",UUID.class),r.getString("title")));
    }
    @Override public Map<UUID, String> titles(Set<UUID> ids) {
        if(ids.isEmpty()) return Map.of();if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");Map<UUID,String> result=new HashMap<>();
        jdbc.query("SELECT id,title FROM movies WHERE id IN (:ids)",Map.of("ids",ids),(r)->{ result.put(r.getObject("id",UUID.class),r.getString("title")); });return Map.copyOf(result);
    }
}
