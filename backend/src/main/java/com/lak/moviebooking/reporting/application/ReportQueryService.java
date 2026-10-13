package com.lak.moviebooking.reporting.application;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
class ReportQueryService implements ReportingQuery {
    private final ReportingMetricsCollector collector;
    private final Clock clock;
    private final Duration refundSla;
    ReportQueryService(ReportingMetricsCollector collector,Clock clock,@Value("${app.reporting.refund-sla-hours:24}") long hours) {
        if(hours<1) throw new IllegalArgumentException("Refund SLA must be positive");this.collector=collector;this.clock=clock;this.refundSla=Duration.ofHours(hours);
    }
    @Override public ReportBreakdown breakdown(ReportingCriteria c,Set<UUID> scope,boolean all) { return collector.breakdown(c,scope,all,clock.instant()); }
    @Override public VoucherReport vouchers(ReportingCriteria c,Set<UUID> scope,boolean all) { return collector.voucherReport(c,scope,all,clock.instant()); }
    @Override public ReportMovieOptions movies(UUID cinema,String q,int page,int size,Set<UUID> scope,boolean all) {
        LocalDate today=clock.instant().atZone(ReportingMetricsCollector.ZONE).toLocalDate();return collector.movieOptions(criteria(today,today,cinema,page,size),q,scope,all);
    }
    private ReportingCriteria criteria(LocalDate from,LocalDate to,UUID cinema,int page,int size) { return new ReportingCriteria(from,to,cinema,null,null,ReportingCriteria.Group.DAY,page,size,"key,asc"); }
    private ReportingMetricsCollector.Metrics sum(Map<LocalDate,ReportingMetricsCollector.Metrics> days) { var total=new ReportingMetricsCollector.Metrics();days.values().forEach(total::add);return total; }
    @Override public ReportSummary summary(LocalDate from,LocalDate to,UUID cinema,Set<UUID> scope,boolean all) {
        var c=criteria(from,to,cinema,0,20);var asOf=clock.instant();var days=collector.daily(c,scope,all);var current=sum(days);
        long length=ChronoUnit.DAYS.between(from,to)+1;var previous=sum(collector.daily(criteria(from.minusDays(length),from.minusDays(1),cinema,0,20),scope,all));
        Comparator<ReportSummary.TopMovie> order=Comparator.comparingLong(ReportSummary.TopMovie::netRevenue).reversed().thenComparing(Comparator.comparingLong(ReportSummary.TopMovie::seatsSold).reversed()).thenComparing(ReportSummary.TopMovie::title).thenComparing(t->t.movieId().toString());
        PriorityQueue<ReportSummary.TopMovie> top=new PriorityQueue<>(order.reversed());
        collector.movieGroups(c,scope,all,(movie,m)->{if(m.gross!=0||m.refunded!=0){top.add(new ReportSummary.TopMovie(movie.id(),movie.title(),m.net(),m.seats));if(top.size()>5)top.poll();}});
        return new ReportSummary(current.net(),current.bookings,current.seats,current.occupancy()==null?0:current.occupancy(),collector.alerts(c,scope,all,asOf,asOf.minus(refundSla)),new ReportSummary.Comparison(previous.net(),previous.bookings,previous.seats),days.entrySet().stream().map(e->new ReportSummary.DailyMetric(e.getKey(),e.getValue().net(),e.getValue().bookings,e.getValue().seats)).toList(),top.stream().sorted(order).toList(),asOf);
    }
}
