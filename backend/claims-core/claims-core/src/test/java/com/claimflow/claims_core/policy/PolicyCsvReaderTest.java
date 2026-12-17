package com.claimflow.claims_core.policy;

import static org.junit.jupiter.api.Assertions.*;

import com.claimflow.claims_core.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class PolicyCsvReaderTest {

    private final PolicyCsvReader reader = new PolicyCsvReader();

    @Test
    void shouldReadHeadersAndCountRows() throws Exception {
        String csv = "POL_NO,INSURED,MOBILE\n"
                + "POL001,Rahul,9876543210\n"
                + "POL002,Amit,9876543211\n";

        MockMultipartFile file = new MockMultipartFile(
                "file", "policies.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        PolicyCsvReader.CsvReadResult result = reader.read(file);

        assertEquals(List.of("POL_NO", "INSURED", "MOBILE"), result.headers());
        assertEquals(2, result.totalRows());
    }

    @Test
    void shouldReturnZeroForHeaderOnlyCsv() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policies.csv", "text/csv",
                "POL_NO,INSURED,MOBILE\n".getBytes(StandardCharsets.UTF_8));

        PolicyCsvReader.CsvReadResult result = reader.read(file);

        assertEquals(3, result.headers().size());
        assertEquals(0, result.totalRows());
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);

        ApiException ex = assertThrows(ApiException.class, () -> reader.read(file));
        assertEquals("CSV file is required.", ex.getMessage());
    }

    @Test
    void shouldHandleUtf8BomHeader() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "policies.csv", "text/csv",
                "\uFEFFPOL_NO,INSURED\nPOL001,Rahul\n".getBytes(StandardCharsets.UTF_8));

        PolicyCsvReader.CsvReadResult result = reader.read(file);

        assertEquals("POL_NO", result.headers().get(0));
        assertEquals(1, result.totalRows());
    }
}
