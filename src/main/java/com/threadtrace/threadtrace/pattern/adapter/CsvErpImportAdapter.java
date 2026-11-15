package com.threadtrace.threadtrace.pattern.adapter;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class CsvErpImportAdapter implements ErpFileImportAdapter {

    @Override
    public boolean supports(String filename) {
        return filename != null && filename.toLowerCase().endsWith(".csv");
    }

    @Override
    public List<StandardizedImportRow> parse(InputStream inputStream) throws Exception {
        List<StandardizedImportRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            int rowNum = 0;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (line.isBlank() || line.trim().startsWith("#")) {
                    continue;
                }
                List<String> cols = splitCsvLine(line);
                // Skip header row
                if (rowNum == 1 && !cols.isEmpty() && "RECORD_TYPE".equalsIgnoreCase(cols.get(0).trim())) {
                    continue;
                }
                rows.add(mapColumns(rowNum, cols));
            }
        }
        return rows;
    }

    private StandardizedImportRow mapColumns(int rowNum, List<String> c) {
        return new StandardizedImportRow(
                rowNum,
                getStr(c, 0),
                getStr(c, 1),
                getStr(c, 2),
                getStr(c, 3),
                getStr(c, 4),
                getStr(c, 5),
                getStr(c, 6),
                getDouble(c, 7),
                getDouble(c, 8),
                getStr(c, 9),
                getDouble(c, 10),
                getDouble(c, 11),
                getStr(c, 12),
                getDouble(c, 13)
        );
    }

    private List<String> splitCsvLine(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                tokens.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        tokens.add(current.toString().trim());
        return tokens;
    }

    private String getStr(List<String> cols, int idx) {
        if (idx >= cols.size()) return null;
        String val = cols.get(idx).trim();
        return val.isEmpty() ? null : val;
    }

    private Double getDouble(List<String> cols, int idx) {
        String s = getStr(cols, idx);
        if (s == null) return null;
        return Double.parseDouble(s);
    }
}