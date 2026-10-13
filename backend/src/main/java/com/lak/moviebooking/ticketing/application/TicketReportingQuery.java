package com.lak.moviebooking.ticketing.application;
import java.util.Set;
import java.util.UUID;
public interface TicketReportingQuery { Set<UUID> issuedFor(Set<UUID> bookingIds); }
