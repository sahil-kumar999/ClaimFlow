package com.claimflow.claims_core;

import com.claimflow.claims_core.policy.PolicyCsvReader;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PolicyCsvReaderTest {

    private final PolicyCsvReader reader = new PolicyCsvReader();

    @Test
    void shouldReadHeadersAndCountRows() throws Exception {
        String csv = "POL_NO,INSURED,MOBILE\n"
                + "POL001,Rahul,9876543210\n"
                + "POL002,Amit,9876543211\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "policies.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        PolicyCsvReader.CsvReadResult result = reader.read(file);

        assertEquals(3, result.headers().size());
        assertEquals(2, result.totalRows());
        assertEquals("POL_NO", result.headers().get(0));
    }

    @Test
    void shouldReturnZeroForHeaderOnlyCsv() throws Exception {
        String csv = "POL_NO,INSURED,MOBILE\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "policies.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        PolicyCsvReader.CsvReadResult result = reader.read(file);

        assertEquals(3, result.headers().size());
        assertEquals(0, result.totalRows());
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.csv",
                "text/csv",
                new byte[0]
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> reader.read(file)
        );
    }
}
