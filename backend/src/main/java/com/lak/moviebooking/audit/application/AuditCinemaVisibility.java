package com.lak.moviebooking.audit.application;
import java.util.UUID;
/** Checks visibility in an independent request transaction; never derives historical log scope. */
public interface AuditCinemaVisibility { boolean exists(UUID cinemaId); }
