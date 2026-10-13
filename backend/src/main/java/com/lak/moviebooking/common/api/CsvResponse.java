package com.lak.moviebooking.common.api;

import com.lak.moviebooking.common.csv.CsvArtifact;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class CsvResponse {
    private CsvResponse() { }
    public static ResponseEntity<byte[]> download(CsvArtifact artifact, String filename) {
        if (!filename.matches("[a-z0-9-]{1,80}\\.csv")) throw new IllegalArgumentException("Unsafe filename");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(artifact.content());
    }
}
