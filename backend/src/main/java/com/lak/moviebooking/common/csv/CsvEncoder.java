package com.lak.moviebooking.common.csv;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Encoding only: callers select columns, authorize rows and bound their number. */
public final class CsvEncoder {
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    public CsvEncoder(String... headers) {
        output.writeBytes(new byte[]{(byte) 0xef, (byte) 0xbb, (byte) 0xbf});
        row((Object[]) headers);
    }
    public void row(Object... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) output.write(',');
            Object cell = cells[i];
            // Numbers remain numbers, including negative VND amounts.
            String value = cell instanceof Number ? cell.toString() : text(cell == null ? "" : cell.toString());
            output.writeBytes(value.getBytes(StandardCharsets.UTF_8));
        }
        output.writeBytes(new byte[]{'\r', '\n'});
    }
    private String text(String value) {
        int first = 0;
        while (first < value.length() && Character.isWhitespace(value.charAt(first))) first++;
        boolean control = !value.isEmpty() && Character.isISOControl(value.charAt(0));
        if (control || first < value.length() && "=+-@".indexOf(value.charAt(first)) >= 0) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
    public byte[] bytes() { return output.toByteArray(); }
}
