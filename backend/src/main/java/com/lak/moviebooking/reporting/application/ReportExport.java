package com.lak.moviebooking.reporting.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.audit.application.ExportAudit;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.common.csv.CsvArtifact;
import org.springframework.stereotype.Service;

@Service
public class ReportExport {
    public enum Type { BREAKDOWN, VOUCHERS }
    private final ReportExportSnapshot snapshot;
    private final ExportAudit audit;
    public ReportExport(ReportExportSnapshot snapshot, ExportAudit audit) { this.snapshot=snapshot; this.audit=audit; }
    public static Type type(String value) {
        try { return Type.valueOf(value); }
        catch(IllegalArgumentException e) { throw ApplicationException.businessRule("INVALID_REPORT_FILTER","Invalid report type"); }
    }
    public CsvArtifact generate(UUID actor, Type type, ReportingCriteria c, Set<UUID> scope, boolean all) {
        Map<String,String> filters=new HashMap<>(Map.of("report",type.name(),"groupBy",c.groupBy().name(),
                "sortDirection",c.descending()?"DESC":"ASC",
                "filterFrom",c.from().atStartOfDay(ReportingMetricsCollector.ZONE).toInstant().toString(),
                "filterTo",c.to().plusDays(1).atStartOfDay(ReportingMetricsCollector.ZONE).toInstant().toString()));
        if(c.movieId()!=null) filters.put("movieId",c.movieId().toString());
        if(c.voucherId()!=null) filters.put("voucherId",c.voucherId().toString());
        CsvArtifact artifact;
        try { artifact=snapshot.generate(type,c,scope,all); }
        catch(RuntimeException failure) { audit.record(actor,c.cinemaId(),"REPORT_EXPORTED",filters,null); throw failure; }
        audit.record(actor,c.cinemaId(),"REPORT_EXPORTED",filters,artifact);
        return artifact;
    }
}
