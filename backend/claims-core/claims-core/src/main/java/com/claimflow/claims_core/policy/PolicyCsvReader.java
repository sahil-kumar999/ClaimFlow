
package com.claimflow.claims_core.policy;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class PolicyCsvReader {

    public record CsvReadResult(
            List<String> headers,
            int totalRows
    ) {}

    public CsvReadResult read(MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file is empty");
        }

        try (
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    file.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build()
                .parse(reader)
        ) {

            List<String> headers =
                    new ArrayList<>(parser.getHeaderNames());

            int totalRows = 0;

            for (CSVRecord record : parser) {
                totalRows++;
            }

            return new CsvReadResult(
                List.copyOf(headers),
                totalRows
            );
        }
    }
}
