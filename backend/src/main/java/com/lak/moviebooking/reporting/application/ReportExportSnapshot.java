package com.lak.moviebooking.reporting.application;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.common.csv.CsvArtifact;
import com.lak.moviebooking.common.csv.CsvEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportExportSnapshot {
    private final ReportingMetricsCollector collector;
    private final Clock clock;
    public ReportExportSnapshot(ReportingMetricsCollector collector, Clock clock) { this.collector=collector; this.clock=clock; }
    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ, timeoutString="${app.export.timeout-seconds:30}")
    public CsvArtifact generate(ReportExport.Type type, ReportingCriteria c, Set<UUID> scope, boolean all) {
        CsvEncoder csv;
        long count;
        if(type==ReportExport.Type.BREAKDOWN) {
            csv=new CsvEncoder("key","label","movieId","cinemaId","showtimeId","startAt","grossRevenue","refundedAmount","netRevenue","bookings","seatsSold","soldSeats","capacity","occupancyPercent");
            count=collector.exportBreakdown(c,scope,all,clock.instant(),r->csv.row(r.key(),r.label(),r.movieId(),r.cinemaId(),r.showtimeId(),r.startAt(),r.grossRevenue(),r.refundedAmount(),r.netRevenue(),r.bookings(),r.seatsSold(),r.soldSeats(),r.capacity(),r.occupancyPercent()));
        } else {
            csv=new CsvEncoder("voucherId","code","paidBookings","paidSeats","discountGranted","grossRevenue","refundedAmount","netRevenue","redemptions","restorations");
            count=collector.exportVouchers(c,scope,all,clock.instant(),r->csv.row(r.voucherId(),r.code(),r.paidBookings(),r.paidSeats(),r.discountGranted(),r.grossRevenue(),r.refundedAmount(),r.netRevenue(),r.redemptions(),r.restorations()));
        }
        return new CsvArtifact(csv.bytes(),count);
    }
}
