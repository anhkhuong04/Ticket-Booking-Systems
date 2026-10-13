package com.lak.moviebooking.reporting.api;

import java.time.LocalDate;
import java.util.UUID;
import com.lak.moviebooking.authorization.application.CinemaScopeAuthorizer;
import com.lak.moviebooking.common.api.CsvResponse;
import com.lak.moviebooking.common.security.AuthenticatedPrincipal;
import com.lak.moviebooking.reporting.application.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/reports/export")
public class ReportExportController {
    private final ReportExport export;
    private final CinemaScopeAuthorizer scope;
    public ReportExportController(ReportExport export, CinemaScopeAuthorizer scope) { this.export=export; this.scope=scope; }
    @GetMapping public ResponseEntity<byte[]> download(@AuthenticationPrincipal AuthenticatedPrincipal actor,
            @RequestParam LocalDate from,@RequestParam LocalDate to,@RequestParam String report,
            @RequestParam(required=false) UUID cinemaId,@RequestParam(required=false) UUID movieId,
            @RequestParam(required=false) UUID voucherId,@RequestParam(defaultValue="DAY") String groupBy,
            @RequestParam(defaultValue="key,asc") String sort) {
        if(cinemaId!=null) scope.requireAccess(actor,cinemaId);
        var type=ReportExport.type(report);
        var criteria=new ReportingCriteria(from,to,cinemaId,movieId,type==ReportExport.Type.VOUCHERS?voucherId:null,
                type==ReportExport.Type.BREAKDOWN?ReportingCriteria.group(groupBy):ReportingCriteria.Group.DAY,0,100,sort);
        var artifact=export.generate(actor.userId(),type,criteria,scope.accessibleCinemaIds(actor),actor.roles().contains("SUPER_ADMIN"));
        return CsvResponse.download(artifact,type==ReportExport.Type.BREAKDOWN?"reports-breakdown.csv":"reports-vouchers.csv");
    }
}
