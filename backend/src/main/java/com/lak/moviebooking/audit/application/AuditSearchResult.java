package com.lak.moviebooking.audit.application;
import java.util.List;
public record AuditSearchResult(List<AuditLogView> content, int page, int size, long totalElements, int totalPages) { }
