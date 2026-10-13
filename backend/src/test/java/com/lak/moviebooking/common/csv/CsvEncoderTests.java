package com.lak.moviebooking.common.csv;

import static org.assertj.core.api.Assertions.assertThat;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CsvEncoderTests {
    @Test void preservesUnicodeQuotesSeparatorsAndNewlinesWithBomAndCrLf() {
        CsvEncoder csv=new CsvEncoder("label","amount");
        csv.row("Phim Việt, \"vé\"\r\ndòng hai",-100000L);
        assertThat(csv.bytes()).startsWith((byte)0xef,(byte)0xbb,(byte)0xbf);
        assertThat(new String(csv.bytes(),StandardCharsets.UTF_8)).isEqualTo("\ufeff\"label\",\"amount\"\r\n\"Phim Việt, \"\"vé\"\"\r\ndòng hai\",-100000\r\n");
    }
    @Test void neutralizesFormulaAndControlPrefixesOnlyForTextCells() {
        CsvEncoder csv=new CsvEncoder("text");
        for(String text:new String[]{"=SUM(1,2)","+1","-1","@SUM(A1)","\tvalue","\rvalue","\nvalue","  =1"}) csv.row(text);
        csv.row(-1L);
        String result=new String(csv.bytes(),StandardCharsets.UTF_8);
        for(String text:new String[]{"=SUM(1,2)","+1","-1","@SUM(A1)","\tvalue","\rvalue","\nvalue","  =1"}) assertThat(result).contains("\"'"+text+"\"\r\n");
        assertThat(result).endsWith("-1\r\n");
    }
}
