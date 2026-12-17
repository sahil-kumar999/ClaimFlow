package com.claimflow.claims_core.policy;

import com.claimflow.claims_core.common.ApiException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.web.multipart.MultipartFile;

public class PolicyCsvReader {

    public record CsvReadResult(List<String> headers, int totalRows) {}

    public CsvReadResult read(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw ApiException.validation("CSV file is required.");
        }

        try (BufferedReader reader = new BufferedReader(
                     new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {

            List<String> headers = normalizeHeaders(parser.getHeaderNames());
            int totalRows = 0;
            for (CSVRecord ignored : parser) {
                totalRows++;
            }
            return new CsvReadResult(List.copyOf(headers), totalRows);
        }
    }

    private static List<String> normalizeHeaders(List<String> headers) {
        List<String> out = new ArrayList<>(headers.size());
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i);
            if (i == 0 && h != null && !h.isEmpty() && h.charAt(0) == '\uFEFF') {
                h = h.substring(1);
            }
            out.add(h);
        }
        return out;
    }
}
