package com.communitybridge.seed;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Reads the four fixed sheets as text. Checks structure and cell types only; SeedValidator checks meaning. */
@Component
@Profile("setup")
public class WorkbookReader {

    static final Map<String, List<String>> SHEETS = new LinkedHashMap<>();

    static {
        SHEETS.put("Organizations", List.of("organization_id", "organization_name"));
        SHEETS.put("Staff", List.of("staff_id", "organization_id", "staff_name", "role"));
        SHEETS.put("Participants", List.of("participant_id", "organization_id", "participant_name"));
        SHEETS.put("Funds", List.of("fund_id", "organization_id", "fund_name", "allocated_amount",
                "opening_committed_amount", "opening_paid_amount"));
    }

    /** One spreadsheet row. A value is null when its cell was already reported as an error. */
    public record SheetRow(int number, Map<String, String> values) {

        String get(String column) {
            return values.get(column);
        }
    }

    /** All sheets as text, with the structural problems found so far. */
    public record RawWorkbook(Map<String, List<SheetRow>> sheets, List<String> errors) {
    }

    /**
     * Reads the file. Every cell must be text, because Excel stores numbers as binary floating point.
     *
     * @throws SeedException when the file cannot be read at all
     */
    public RawWorkbook read(Path file) {
        List<String> errors = new ArrayList<>();
        Map<String, List<SheetRow>> sheets = new LinkedHashMap<>();
        try (InputStream in = Files.newInputStream(file); Workbook workbook = WorkbookFactory.create(in)) {
            SHEETS.forEach((name, columns) -> sheets.put(name, readSheet(workbook.getSheet(name), name, columns, errors)));
        } catch (IOException | RuntimeException e) {
            throw new SeedException(List.of("Cannot read workbook " + file + ": " + e.getMessage()));
        }
        return new RawWorkbook(sheets, errors);
    }

    private static List<SheetRow> readSheet(Sheet sheet, String name, List<String> columns, List<String> errors) {
        if (sheet == null) {
            errors.add(name + ": sheet is missing");
            return List.of();
        }
        Map<String, Integer> positions = readHeader(sheet.getRow(0), name, columns, errors);
        List<SheetRow> rows = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row != null && !isBlank(row)) {
                rows.add(readRow(row, i + 1, name, positions, errors));
            }
        }
        return rows;
    }

    private static Map<String, Integer> readHeader(Row header, String sheet, List<String> columns, List<String> errors) {
        Map<String, Integer> positions = new LinkedHashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                String title = cell.getCellType() == CellType.STRING ? cell.getStringCellValue().trim() : cell.toString();
                if (title.isEmpty()) {
                    continue;
                }
                if (!columns.contains(title)) {
                    errors.add(sheet + "!1 " + title + ": unknown column");
                } else if (positions.putIfAbsent(title, cell.getColumnIndex()) != null) {
                    errors.add(sheet + "!1 " + title + ": column appears twice");
                }
            }
        }
        for (String column : columns) {
            if (!positions.containsKey(column)) {
                errors.add(sheet + "!1 " + column + ": column is missing");
            }
        }
        return positions;
    }

    private static SheetRow readRow(Row row, int number, String sheet, Map<String, Integer> positions, List<String> errors) {
        Map<String, String> values = new LinkedHashMap<>();
        positions.forEach((column, index) -> {
            Cell cell = row.getCell(index);
            String place = sheet + "!" + number + " " + column + ": ";
            if (cell == null || cell.getCellType() == CellType.BLANK) {
                errors.add(place + "value is missing");
            } else if (cell.getCellType() != CellType.STRING) {
                errors.add(place + "cell must be text, not " + cell.getCellType());
            } else if (cell.getStringCellValue().isBlank()) {
                errors.add(place + "value is missing");
            } else {
                values.put(column, cell.getStringCellValue().trim());
            }
        });
        return new SheetRow(number, values);
    }

    private static boolean isBlank(Row row) {
        for (Cell cell : row) {
            boolean blank = cell.getCellType() == CellType.BLANK
                    || cell.getCellType() == CellType.STRING && cell.getStringCellValue().isBlank();
            if (!blank) {
                return false;
            }
        }
        return true;
    }
}
