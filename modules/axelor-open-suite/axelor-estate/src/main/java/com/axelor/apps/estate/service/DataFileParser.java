package com.axelor.apps.estate.service;

import com.axelor.apps.estate.util.UnifiedReceiptServiceUtil;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.ss.usermodel.*;

import javax.inject.Singleton;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Singleton
public class DataFileParser {

    public static List<Map<String, String>> parseAndNormalizeFile(
            byte[] fileData, SupplierDataProcessor processor) throws IOException {
        List<List<String>> dataRows;
        Map<String, Integer> headerIndexMap;
        List<String> sortedFileHeaders;
        Map<String, String> headerMapping;

        try (ByteArrayInputStream bis = new ByteArrayInputStream(fileData)) {
            Workbook workbook;
            try {
                workbook = WorkbookFactory.create(bis);
            } catch (org.apache.poi.hssf.OldExcelFormatException e) {
                throw new IllegalArgumentException(
                        "Формат файла не поддерживается. Пожалуйста, откройте файл в Excel и сохраните его в современном формате (.xlsx), затем повторите загрузку.");
            } catch (InvalidFormatException e) {
                throw new RuntimeException(e);
            }

            Sheet sheet = workbook.getSheetAt(0);
            if (sheet.getLastRowNum() < 1) return Collections.emptyList();

            Row headerRow = sheet.getRow(0);
            headerIndexMap = parseHeaders(headerRow);

            if (processor instanceof TazalykDataProcessor tazalykProcessor) {
                Set<String> availableHeaders = headerIndexMap.keySet();
                tazalykProcessor.detectFileType(availableHeaders);
            }

            if (processor instanceof TazalykDataProcessor tazalykProcessor) {
                headerMapping =
                        tazalykProcessor
                                .getRequiredHeaderMapping();
            } else {
                headerMapping = processor.getHeaderMapping();
            }

            Set<String> requiredFileHeaders = new HashSet<>(headerMapping.values());

            Set<String> missingHeaders = new HashSet<>(requiredFileHeaders);
            missingHeaders.removeAll(headerIndexMap.keySet());

            sortedFileHeaders =
                    headerIndexMap.entrySet().stream()
                            .sorted(Map.Entry.comparingByValue())
                            .map(Map.Entry::getKey)
                            .collect(Collectors.toList());

            DataFormatter formatter = new DataFormatter();
            dataRows =
                    StreamSupport.stream(sheet.spliterator(), false)
                            .skip(1)
                            .filter(Objects::nonNull)
                            .map(
                                    row -> {
                                        List<String> cellValues = new ArrayList<>();
                                        for (String header : sortedFileHeaders) {
                                            Integer cellIndex = headerIndexMap.get(header);
                                            Cell cell = row.getCell(cellIndex);
                                            cellValues.add(cell != null ? formatter.formatCellValue(cell).trim() : "");
                                        }
                                        return cellValues;
                                    })
                            .collect(Collectors.toList());
        }

        Map<String, String> reverseMapping =
                headerMapping.entrySet().stream()
                        .collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
        Set<String> requiredCanonical = processor.getRequiredCanonicalHeaders();

        return dataRows.parallelStream()
                .map(
                        rowValues -> {
                            Map<String, String> normalizedRecord = new HashMap<>();
                            for (int i = 0; i < sortedFileHeaders.size(); i++) {
                                String headerFromFile = sortedFileHeaders.get(i);
                                String canonicalHeader = reverseMapping.get(headerFromFile);
                                if (canonicalHeader != null) {
                                    normalizedRecord.put(canonicalHeader, rowValues.get(i));
                                }
                            }
                            return normalizedRecord;
                        })
                .filter(
                        recordMap ->
                                requiredCanonical.stream()
                                        .allMatch(key -> !UnifiedReceiptServiceUtil.isEmpty(recordMap.get(key))))
                .collect(Collectors.toList());
    }

    private static Map<String, Integer> parseHeaders(Row headerRow) {
        if (headerRow == null) return Collections.emptyMap();
        Map<String, Integer> headerMap = new HashMap<>();
        DataFormatter formatter = new DataFormatter();
        for (Cell cell : headerRow) {
            String headerValue = formatter.formatCellValue(cell).trim();
            if (!UnifiedReceiptServiceUtil.isEmpty(headerValue)) {
                headerMap.put(headerValue, cell.getColumnIndex());
            }
        }
        return headerMap;
    }
}
