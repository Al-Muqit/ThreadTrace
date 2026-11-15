package com.threadtrace.threadtrace.pattern.adapter;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
public class ExcelXlsxErpImportAdapter implements ErpFileImportAdapter {

    @Override
    public boolean supports(String filename) {
        return filename != null && filename.toLowerCase().endsWith(".xlsx");
    }

    @Override
    public List<StandardizedImportRow> parse(InputStream inputStream) throws Exception {
        Map<String, byte[]> zipEntries = new HashMap<>();
        try (ZipInputStream zis = new ZipInputStream(inputStream)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                zis.transferTo(baos);
                zipEntries.put(entry.getName(), baos.toByteArray());
            }
        }

        List<String> sharedStrings = parseSharedStrings(zipEntries.get("xl/sharedStrings.xml"));
        byte[] sheetBytes = zipEntries.get("xl/worksheets/sheet1.xml");
        if (sheetBytes == null) {
            throw new IllegalArgumentException("Invalid .xlsx workbook: missing xl/worksheets/sheet1.xml");
        }

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(sheetBytes));

        NodeList rowNodes = doc.getElementsByTagName("row");
        List<StandardizedImportRow> result = new ArrayList<>();

        for (int i = 0; i < rowNodes.getLength(); i++) {
            Element rowEl = (Element) rowNodes.item(i);
            int rowNum = Integer.parseInt(rowEl.getAttribute("r"));
            Map<Integer, String> cellMap = extractRowCells(rowEl, sharedStrings);

            if (cellMap.isEmpty()) continue;
            if (rowNum == 1 && "RECORD_TYPE".equalsIgnoreCase(cellMap.getOrDefault(0, "").trim())) {
                continue; // Skip header row
            }

            result.add(new StandardizedImportRow(
                    rowNum,
                    getStr(cellMap, 0),
                    getStr(cellMap, 1),
                    getStr(cellMap, 2),
                    getStr(cellMap, 3),
                    getStr(cellMap, 4),
                    getStr(cellMap, 5),
                    getStr(cellMap, 6),
                    getDouble(cellMap, 7),
                    getDouble(cellMap, 8),
                    getStr(cellMap, 9),
                    getDouble(cellMap, 10),
                    getDouble(cellMap, 11),
                    getStr(cellMap, 12),
                    getDouble(cellMap, 13)
            ));
        }
        return result;
    }

    private List<String> parseSharedStrings(byte[] xmlBytes) throws Exception {
        List<String> strings = new ArrayList<>();
        if (xmlBytes == null) return strings;

        DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(xmlBytes));
        NodeList siNodes = doc.getElementsByTagName("si");
        for (int i = 0; i < siNodes.getLength(); i++) {
            strings.add(siNodes.item(i).getTextContent());
        }
        return strings;
    }

    private Map<Integer, String> extractRowCells(Element rowEl, List<String> sharedStrings) {
        Map<Integer, String> cells = new HashMap<>();
        NodeList cellNodes = rowEl.getElementsByTagName("c");
        for (int j = 0; j < cellNodes.getLength(); j++) {
            Element cEl = (Element) cellNodes.item(j);
            String cellRef = cEl.getAttribute("r"); // e.g., "A2", "C2"
            int colIdx = columnLetterToIndex(cellRef);
            String type = cEl.getAttribute("t");

            NodeList vNodes = cEl.getElementsByTagName("v");
            if (vNodes.getLength() > 0) {
                String rawVal = vNodes.item(0).getTextContent();
                if ("s".equals(type)) {
                    int ssIdx = Integer.parseInt(rawVal);
                    cells.put(colIdx, ssIdx < sharedStrings.size() ? sharedStrings.get(ssIdx) : rawVal);
                } else {
                    cells.put(colIdx, rawVal);
                }
            } else {
                NodeList isNodes = cEl.getElementsByTagName("is");
                if (isNodes.getLength() > 0) {
                    cells.put(colIdx, isNodes.item(0).getTextContent());
                }
            }
        }
        return cells;
    }

    private int columnLetterToIndex(String cellRef) {
        int col = 0;
        for (int i = 0; i < cellRef.length(); i++) {
            char ch = cellRef.charAt(i);
            if (Character.isLetter(ch)) {
                col = col * 26 + (Character.toUpperCase(ch) - 'A' + 1);
            } else {
                break;
            }
        }
        return col - 1;
    }

    private String getStr(Map<Integer, String> map, int idx) {
        String val = map.get(idx);
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private Double getDouble(Map<Integer, String> map, int idx) {
        String val = getStr(map, idx);
        return val == null ? null : Double.parseDouble(val);
    }
}