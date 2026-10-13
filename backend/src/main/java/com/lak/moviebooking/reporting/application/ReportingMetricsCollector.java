package com.lak.moviebooking.reporting.application;

import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import com.lak.moviebooking.booking.application.BookingReportingQuery;
import com.lak.moviebooking.booking.application.BookingReportingQuery.BookingFact;
import com.lak.moviebooking.catalog.application.MovieReportingQuery;
import com.lak.moviebooking.cinema.application.CinemaReportingQuery;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.payment.application.PaymentReportingQuery;
import com.lak.moviebooking.refund.application.RefundReportingQuery;
import com.lak.moviebooking.showtime.application.ShowtimeReportingQuery;
import com.lak.moviebooking.showtime.application.ShowtimeReportingQuery.ShowtimeFact;
import com.lak.moviebooking.ticketing.application.TicketReportingQuery;
import com.lak.moviebooking.voucher.application.VoucherReportingQuery;
import org.springframework.stereotype.Component;

/** Bounded source batches; complete one dimension at a time and retain only the requested page. */
@Component
class ReportingMetricsCollector {
    static final ZoneId ZONE=ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int BATCH=500;
    private final BookingReportingQuery bookings;
    private final PaymentReportingQuery payments;
    private final RefundReportingQuery refunds;
    private final ShowtimeReportingQuery showtimes;
    private final CinemaReportingQuery cinemas;
    private final MovieReportingQuery movies;
    private final VoucherReportingQuery vouchers;
    private final TicketReportingQuery tickets;
    ReportingMetricsCollector(BookingReportingQuery bookings, PaymentReportingQuery payments, RefundReportingQuery refunds,
            ShowtimeReportingQuery showtimes, CinemaReportingQuery cinemas, MovieReportingQuery movies,
            VoucherReportingQuery vouchers, TicketReportingQuery tickets) {
        this.bookings=bookings;this.payments=payments;this.refunds=refunds;this.showtimes=showtimes;
        this.cinemas=cinemas;this.movies=movies;this.vouchers=vouchers;this.tickets=tickets;
    }
    private record Context(ReportingCriteria criteria, Set<UUID> scope, boolean all, Instant from, Instant to) {
        Context(ReportingCriteria c, Set<UUID> scope, boolean all) {
            this(c,Set.copyOf(scope),all,c.from().atStartOfDay(ZONE).toInstant(),c.to().plusDays(1).atStartOfDay(ZONE).toInstant());
            if(!all && scope.isEmpty()) throw ApplicationException.forbidden("CINEMA_SCOPE_DENIED","No authorized cinemas");
            if(c.cinemaId()!=null && !all && !scope.contains(c.cinemaId())) throw ApplicationException.forbidden("CINEMA_SCOPE_DENIED","Cinema is not authorized");
        }
        Context movie(UUID movie) { return new Context(criteria.withMovie(movie),scope,all); }
        Context cinema(UUID cinema) { return new Context(criteria.withCinema(cinema),scope,all); }
    }
    private record ScopedShow(ShowtimeFact fact, CinemaReportingQuery.AuditoriumFact auditorium) { }
    static class Metrics {
        long gross, refunded, bookings, seats, sold, capacity, discount, redeemed, restored;
        void add(Metrics o) { gross=Math.addExact(gross,o.gross);refunded=Math.addExact(refunded,o.refunded);bookings=Math.addExact(bookings,o.bookings);seats=Math.addExact(seats,o.seats);sold=Math.addExact(sold,o.sold);capacity=Math.addExact(capacity,o.capacity);discount=Math.addExact(discount,o.discount);redeemed=Math.addExact(redeemed,o.redeemed);restored=Math.addExact(restored,o.restored); }
        boolean hasFacts() { return gross!=0 || refunded!=0 || bookings!=0 || seats!=0 || capacity!=0 || redeemed!=0 || restored!=0; }
        long net() { return Math.subtractExact(gross,refunded); }
        Long occupancy() { return capacity==0?null:BigInteger.valueOf(sold).multiply(BigInteger.valueOf(100)).divide(BigInteger.valueOf(capacity)).longValueExact(); }
        ReportTotals totals() { return new ReportTotals(gross,refunded,net(),bookings,seats,sold,capacity,occupancy()); }
        VoucherReport.Totals voucherTotals() { return new VoucherReport.Totals(bookings,seats,discount,gross,refunded,net(),redeemed,restored); }
        ReportBreakdown.Row row(String key,String label,UUID movie,UUID cinema,UUID showtime) { return row(key,label,movie,cinema,showtime,null); }
        ReportBreakdown.Row row(String key,String label,UUID movie,UUID cinema,UUID showtime,Instant start) { return new ReportBreakdown.Row(key,label,movie,cinema,showtime,start,gross,refunded,net(),bookings,seats,sold,capacity,occupancy()); }
    }
    private static class Page<T> {
        final List<T> rows=new ArrayList<>(); final long offset; final int size; long count; final Consumer<T> visitor;
        Page(int page,int size) { this(page,size,null); }
        Page(int page,int size,Consumer<T> visitor) { this.offset=(long)page*size;this.size=size;this.visitor=visitor; }
        void add(T row) {
            if(visitor!=null) {
                if(count>=10_000) throw ApplicationException.businessRule("EXPORT_LIMIT_EXCEEDED","Export is limited to 10000 rows");
                visitor.accept(row);
            } else if(count>=offset && count-offset<size) rows.add(row);
            count++;
        }
        int pages() { return Math.toIntExact((count+size-1)/size); }
    }
    private List<ScopedShow> scoped(List<ShowtimeFact> facts, Context x) {
        var rooms=cinemas.auditoriums(facts.stream().map(ShowtimeFact::auditoriumId).collect(Collectors.toSet()));
        return facts.stream().filter(f -> {
            var room=rooms.get(f.auditoriumId());
            return room!=null && (x.all || x.scope.contains(room.cinemaId()))
                    && (x.criteria.cinemaId()==null || x.criteria.cinemaId().equals(room.cinemaId()))
                    && (x.criteria.movieId()==null || x.criteria.movieId().equals(f.movieId()));
        }).map(f->new ScopedShow(f,rooms.get(f.auditoriumId()))).toList();
    }
    private boolean scanShowBatches(Context x, Set<UUID> rooms, boolean desc, Predicate<List<ScopedShow>> visit) {
        UUID after=null;
        while(true) {
            var batch=showtimes.batch(x.criteria.movieId(),rooms,after,desc,BATCH,x.from,x.to);
            if(batch.isEmpty()) return true;
            if(!visit.test(scoped(batch,x))) return false;
            after=batch.getLast().id();if(batch.size()<BATCH) return true;
        }
    }
    private boolean scanShows(Context x, boolean ordered, Predicate<List<ScopedShow>> visit) {
        // SHOWTIME pages keep global UUID order across several assigned cinemas.
        if(ordered || x.all && x.criteria.cinemaId()==null) return scanShowBatches(x,null,x.criteria.descending(),visit);
        UUID cinemaAfter=null;
        while(true) {
            var cinemaBatch=cinemas.batch(x.criteria.cinemaId(),x.scope,x.all,cinemaAfter,false,BATCH);
            if(cinemaBatch.isEmpty()) return true;
            for(var cinema:cinemaBatch) {
                UUID roomAfter=null;
                while(true) {
                    var roomBatch=cinemas.auditoriumIds(cinema.id(),roomAfter,BATCH);
                    if(roomBatch.isEmpty()) break;
                    if(!scanShowBatches(x,Set.copyOf(roomBatch),false,visit)) return false;
                    roomAfter=roomBatch.getLast();if(roomBatch.size()<BATCH) break;
                }
            }
            cinemaAfter=cinemaBatch.getLast().id();if(cinemaBatch.size()<BATCH) return true;
        }
    }
    private void bookingBatches(Set<UUID> shows, UUID voucher, Consumer<List<BookingFact>> visit) {
        UUID after=null;
        while(true) { var batch=bookings.batch(shows,voucher,after,BATCH);if(batch.isEmpty()) return;visit.accept(batch);after=batch.getLast().id();if(batch.size()<BATCH) return; }
    }
    private void financial(Context x, List<BookingFact> rows, Function<LocalDate,Metrics> bucket) {
        financial(x,rows,(booking,date)->bucket.apply(date));
    }
    private void financial(Context x, List<BookingFact> rows, java.util.function.BiFunction<BookingFact,LocalDate,Metrics> bucket) {
        if(rows.isEmpty()) return;
        var byId=rows.stream().collect(Collectors.toMap(BookingFact::id,Function.identity()));
        for(var paid:payments.paid(byId.keySet(),x.from,x.to)) {
            var booking=byId.get(paid.bookingId());var m=bucket.apply(booking,paid.date());
            m.gross=Math.addExact(m.gross,paid.amount());m.bookings=Math.addExact(m.bookings,1);m.seats=Math.addExact(m.seats,booking.seats());m.discount=Math.addExact(m.discount,booking.discountAmount());
        }
        for(var refund:refunds.refunded(byId.keySet(),x.from,x.to)) { var m=bucket.apply(byId.get(refund.bookingId()),refund.date());m.refunded=Math.addExact(m.refunded,refund.amount()); }
    }
    Map<LocalDate,Metrics> daily(ReportingCriteria criteria, Set<UUID> scope, boolean all) {
        Context x=new Context(criteria,scope,all);Map<LocalDate,Metrics> result=new TreeMap<>();
        criteria.from().datesUntil(criteria.to().plusDays(1)).forEach(day->result.put(day,new Metrics()));
        scanShows(x,false,batch->{
            for(var show:batch) if(show.fact.capacity()>0) { var m=result.get(show.fact.startAt().atZone(ZONE).toLocalDate());m.capacity=Math.addExact(m.capacity,show.fact.capacity());m.sold=Math.addExact(m.sold,show.fact.sold()); }
            bookingBatches(batch.stream().map(s->s.fact.id()).collect(Collectors.toSet()),null,rows->financial(x,rows,result::get));return true;
        });return result;
    }
    private Metrics aggregate(Context x) {
        Metrics result=new Metrics();
        scanShows(x,false,batch->{
            for(var show:batch) { result.sold=Math.addExact(result.sold,show.fact.sold());result.capacity=Math.addExact(result.capacity,show.fact.capacity()); }
            bookingBatches(batch.stream().map(s->s.fact.id()).collect(Collectors.toSet()),null,rows->financial(x,rows,day->result));return true;
        });return result;
    }
    void movieGroups(ReportingCriteria c,Set<UUID> scope,boolean all,java.util.function.BiConsumer<MovieReportingQuery.MovieFact,Metrics> visit) {
        Context x=new Context(c,scope,all);UUID after=null;
        while(true) { var batch=movies.batch(c.movieId(),after,c.descending(),BATCH);if(batch.isEmpty()) return;
            for(var movie:batch) { var m=aggregate(x.movie(movie.id()));if(m.hasFacts()) visit.accept(movie,m); }
            after=batch.getLast().id();if(batch.size()<BATCH) return;
        }
    }
    ReportBreakdown breakdown(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf) {
        return breakdown(c,scope,all,asOf,new Page<>(c.page(),c.size()));
    }
    long exportBreakdown(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf,Consumer<ReportBreakdown.Row> visit) {
        return breakdown(c,scope,all,asOf,new Page<>(0,100,visit)).totalElements();
    }
    private ReportBreakdown breakdown(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf,Page<ReportBreakdown.Row> page) {
        Context x=new Context(c,scope,all);Metrics total=new Metrics();
        switch(c.groupBy()) {
            case DAY -> { var days=daily(c,scope,all);var entries=new ArrayList<>(days.entrySet());if(c.descending()) java.util.Collections.reverse(entries);for(var entry:entries) { total.add(entry.getValue());page.add(entry.getValue().row(entry.getKey().toString(),entry.getKey().toString(),null,null,null)); } }
            case MOVIE -> movieGroups(c,scope,all,(movie,m)->{ total.add(m);page.add(m.row(movie.id().toString(),movie.title(),movie.id(),null,null)); });
            case CINEMA -> {
                UUID after=null;while(true) { var batch=cinemas.batch(c.cinemaId(),scope,all,after,c.descending(),BATCH);if(batch.isEmpty()) break;
                    for(var cinema:batch) { var m=aggregate(x.cinema(cinema.id()));if(m.hasFacts()) { total.add(m);page.add(m.row(cinema.id().toString(),cinema.name(),null,cinema.id(),null)); } }
                    after=batch.getLast().id();if(batch.size()<BATCH) break;
                }
            }
            case SHOWTIME -> scanShows(x,true,batch->{
                var titles=movies.titles(batch.stream().map(s->s.fact.movieId()).collect(Collectors.toSet()));
                Map<UUID,Metrics> metrics=new java.util.HashMap<>();
                for(var show:batch) {
                    Metrics m=new Metrics();m.sold=show.fact.sold();m.capacity=show.fact.capacity();
                    metrics.put(show.fact.id(),m);
                }
                // One source cursor for a bounded showtime batch, including refund-only rows.
                bookingBatches(metrics.keySet(),null,rows->financial(x,rows,(booking,date)->metrics.get(booking.showtimeId())));
                for(var show:batch) {
                    Metrics m=metrics.get(show.fact.id());
                    if(m.hasFacts()) { total.add(m);String label=titles.getOrDefault(show.fact.movieId(),show.fact.movieId().toString());page.add(m.row(show.fact.id().toString(),label,show.fact.movieId(),show.auditorium.cinemaId(),show.fact.id(),show.fact.startAt())); }
                }return true;
            });
        }
        return new ReportBreakdown(c.groupBy().name(),total.totals(),asOf,List.copyOf(page.rows),c.page(),c.size(),page.count,page.pages());
    }
    VoucherReport voucherReport(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf) {
        return voucherReport(c,scope,all,asOf,new Page<>(c.page(),c.size()));
    }
    long exportVouchers(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf,Consumer<VoucherReport.Row> visit) {
        return voucherReport(c,scope,all,asOf,new Page<>(0,100,visit)).totalElements();
    }
    private VoucherReport voucherReport(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf,Page<VoucherReport.Row> page) {
        Context x=new Context(c,scope,all);Metrics total=new Metrics();UUID after=null;
        while(true) { var batch=vouchers.batch(c.voucherId(),after,c.descending(),BATCH);if(batch.isEmpty()) break;
            for(var voucher:batch) {
                Metrics m=new Metrics();
                bookingBatches(null,voucher.id(),rows->{
                    var shows=scoped(showtimes.find(rows.stream().map(BookingFact::showtimeId).collect(Collectors.toSet()),x.from,x.to),x).stream().map(s->s.fact.id()).collect(Collectors.toSet());
                    var eligible=rows.stream().filter(b->shows.contains(b.showtimeId())).toList();financial(x,eligible,day->m);
                    vouchers.lifecycle(eligible.stream().map(BookingFact::id).collect(Collectors.toSet()),x.from,x.to).values().forEach(l->{ m.redeemed=Math.addExact(m.redeemed,l.redemptions());m.restored=Math.addExact(m.restored,l.restorations()); });
                });
                if(m.hasFacts()) { total.add(m);page.add(new VoucherReport.Row(voucher.id(),voucher.code(),m.bookings,m.seats,m.discount,m.gross,m.refunded,m.net(),m.redeemed,m.restored)); }
            }after=batch.getLast().id();if(batch.size()<BATCH) break;
        }return new VoucherReport(total.voucherTotals(),asOf,List.copyOf(page.rows),c.page(),c.size(),page.count,page.pages());
    }
    ReportMovieOptions movieOptions(ReportingCriteria c,String query,Set<UUID> scope,boolean all) {
        Context x=new Context(c,scope,all);Page<ReportMovieOptions.Movie> page=new Page<>(c.page(),c.size());String q=query==null?"":query.trim().toLowerCase(java.util.Locale.ROOT);UUID after=null;
        if(q.length()>120) throw ApplicationException.businessRule("INVALID_REPORT_FILTER","Movie search is too long");
        while(true) { var batch=movies.batch(null,after,false,BATCH);if(batch.isEmpty()) break;
            for(var movie:batch) if(movie.title().toLowerCase(java.util.Locale.ROOT).contains(q)) {
                boolean[] found={false};scanShows(x.movie(movie.id()),false,shows->{ found[0]=!shows.isEmpty();return !found[0]; });
                if(found[0]) page.add(new ReportMovieOptions.Movie(movie.id(),movie.title()));
            }after=batch.getLast().id();if(batch.size()<BATCH) break;
        }return new ReportMovieOptions(List.copyOf(page.rows),c.page(),c.size(),page.count,page.pages());
    }
    ReportSummary.OperationalAlerts alerts(ReportingCriteria c,Set<UUID> scope,boolean all,Instant asOf,Instant refundOverdueBefore) {
        Context x=new Context(c,scope,all);long[] counts=new long[7];
        scanShows(x,false,batch->{
            var byShow=batch.stream().collect(Collectors.toMap(s->s.fact.id(),Function.identity()));
            bookingBatches(byShow.keySet(),null,rows->{
                var ids=rows.stream().map(BookingFact::id).collect(Collectors.toSet());var flags=refunds.flags(ids,refundOverdueBefore);var issued=tickets.issuedFor(ids);
                for(var b:rows) {
                    var f=flags.getOrDefault(b.id(),new RefundReportingQuery.Flags(false,false));
                    boolean review=b.status().equals("PAYMENT_REVIEW"), overdue=b.status().equals("PENDING_PAYMENT")&&b.paymentDeadline().isBefore(asOf), overdueRefund=b.status().equals("REFUND_PENDING")&&f.overdue(), failed=f.failed(), cancelled=byShow.get(b.showtimeId()).fact.status().equals("CANCELLED")&&Set.of("PAID","PAYMENT_REVIEW","REFUND_PENDING").contains(b.status()), missing=b.status().equals("PAID")&&!issued.contains(b.id());
                    if(review||overdue||overdueRefund||failed||cancelled||missing) counts[0]++;
                    if(review)counts[1]++;if(overdue)counts[2]++;if(overdueRefund)counts[3]++;if(failed)counts[4]++;if(cancelled)counts[5]++;if(missing)counts[6]++;
                }
            });return true;
        });return new ReportSummary.OperationalAlerts(counts[0],counts[1],counts[2],counts[3],counts[4],counts[5],counts[6]);
    }
}
