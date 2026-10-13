package com.lak.moviebooking.audit.application;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
/** Defense for legacy metadata: exposing a field name alone does not prove its value is safe. */
public final class AuditMetadata {
    private AuditMetadata() { }
    public static Map<String, String> safe(Map<String, Object> values) {
        Map<String, String> safe = new LinkedHashMap<>();
        values.forEach((key, value) -> { if (value instanceof String text && AuditRecord.isSafeField(key) && valid(key, text)) safe.put(key, text); });
        return Map.copyOf(safe);
    }
    private static boolean valid(String key, String value) {
        if (value.length() > 2048) return false;
        String name = key.toLowerCase(java.util.Locale.ROOT);
        if (name.equals("filterfrom") || name.equals("filterto")) { try { Instant.parse(value); return true; } catch (java.time.format.DateTimeParseException ignored) { return false; } }
        if (name.equals("filterentitytype")) return value.matches("[a-z][a-z0-9_]{0,119}");
        if (name.equals("filterrequestid")) return value.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}");
        if ("null".equals(value)) return true;
        if (name.endsWith("movieids") || name.endsWith("cinemaids")) {
            if (!value.startsWith("[") || !value.endsWith("]")) return false;
            String ids = value.substring(1, value.length() - 1);
            if (ids.isBlank()) return true;
            String[] parts = ids.split(",");
            if (parts.length > 50) return false;
            for (String part : parts) if (!uuid(part.trim())) return false;
            return true;
        }
        if (name.endsWith("id")) return uuid(value);
        if (name.endsWith("at")) { try { Instant.parse(value); return true; } catch (java.time.format.DateTimeParseException ignored) { return false; } }
        if (name.endsWith("amount") || name.endsWith("value") || name.endsWith("limit") || name.endsWith("count") || name.equals("version") || name.equals("sizebytes")) return value.matches("[0-9]{1,19}");
        if (name.equals("contenttype")) return value.matches("(image/(jpeg|png|webp)|video/(mp4|webm))");
        if (name.equals("path")) return value.matches("/api/[A-Za-z0-9/_-]{0,240}");
        return value.matches("[A-Z][A-Z0-9_-]{0,119}");
    }
    private static boolean uuid(String value) { return value.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") && UUID.fromString(value) != null; }
}
