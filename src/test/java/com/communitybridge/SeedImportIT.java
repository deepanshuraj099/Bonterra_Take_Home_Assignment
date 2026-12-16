package com.communitybridge;

import static org.assertj.core.api.Assertions.assertThat;

import com.communitybridge.seed.SeedException;
import com.communitybridge.seed.SeedRunner;
import com.communitybridge.support.IntegrationTest;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;

/** The setup command: load, repeat, and refuse a bad workbook without touching the data. */
class SeedImportIT extends IntegrationTest {

    @TempDir
    Path folder;

    @Autowired
    SeedRunner runner;

    @Test
    @DisplayName("TC-DAT-01 Setup loads the fixtures of both nonprofits")
    void loadsFixtures() {
        Map<String, Object> counts = jdbc.queryForMap("""
                SELECT (SELECT count(*) FROM organization) organizations, (SELECT count(*) FROM staff) staff,
                       (SELECT count(*) FROM participant) participants, (SELECT count(*) FROM fund) funds,
                       (SELECT count(*) FROM fund_ledger WHERE entry_type = 'OPENING_PAID') openings
                """);
        assertThat(counts).containsEntry("organizations", 2L).containsEntry("staff", 6L)
                .containsEntry("participants", 4L).containsEntry("funds", 5L).containsEntry("openings", 2L);
        assertFund("F-A-TRANSPORT", "0", "250");
    }

    @Test
    @DisplayName("TC-DAT-02 Running setup again gives identical data and removes requests")
    void resetIsRepeatable() {
        String before = snapshot();
        approved("F-A-RENT", "300.00", "key-reset-1");
        runner.run(null);
        assertThat(runner.getExitCode()).isZero();
        assertThat(snapshot()).isEqualTo(before);
        assertThat(requestCount()).isZero();
    }

    @Test
    @DisplayName("TC-DAT-03 A bad workbook reports every error and changes nothing")
    void refusesBadWorkbook() throws IOException {
        Path bad = folder.resolve("bad.xlsx");
        try (InputStream in = Files.newInputStream(WORKBOOK); Workbook book = WorkbookFactory.create(in)) {
            cell(book, "Staff", 2, 0).setCellValue("cw_org_a");         // duplicate ID
            cell(book, "Staff", 3, 3).setCellValue("CASE_WORKER");      // org_a loses its finance role
            cell(book, "Participants", 1, 1).setCellValue("org_x");     // unknown organization
            cell(book, "Participants", 0, 2).setCellValue("full_name"); // one unknown and one missing column
            cell(book, "Funds", 1, 4).setCellValue("50.00");            // opening commitment
            cell(book, "Funds", 2, 3).setCellValue(500.0);              // numeric cell
            cell(book, "Funds", 3, 5).setCellValue("2000.01");          // more paid than allocated
            cell(book, "Funds", 4, 3).setCellValue("8,000");            // not an amount
            try (OutputStream out = Files.newOutputStream(bad)) {
                book.write(out);
            }
        }
        String request = pending("F-A-RENT", "300.00", "key-keep-01");
        String before = snapshot();

        SeedRunner badRun = new SeedRunner(reader, validator, importer, bad);
        badRun.run(null);

        assertThat(badRun.getExitCode()).isEqualTo(1);
        assertThat(snapshot()).isEqualTo(before);
        assertThat(statusOf(request)).isEqualTo("PENDING");
        List<String> errors = errorsOf(bad);
        for (String expected : List.of(
                "Staff!3 staff_id: duplicate ID",
                "Staff: organization org_a has no FINANCE_STAFF",
                "Participants!2 organization_id: unknown organization",
                "Participants!1 full_name: unknown column",
                "Participants!1 participant_name: column is missing",
                "Funds!2 opening_committed_amount: must be 0.00",
                "Funds!3 allocated_amount: cell must be text",
                "Funds!4 opening_paid_amount: is more than",
                "Funds!5 allocated_amount: must be an amount")) {
            assertThat(errors).as(expected).anyMatch(error -> error.startsWith(expected));
        }
    }

    @Test
    @DisplayName("TC-DAT-06 A missing workbook file is reported and changes nothing")
    void reportsMissingFile() {
        String before = snapshot();
        SeedRunner missing = new SeedRunner(reader, validator, importer, folder.resolve("none.xlsx"));
        missing.run(null);
        assertThat(missing.getExitCode()).isEqualTo(1);
        assertThat(snapshot()).isEqualTo(before);
    }

    private String snapshot() {
        return Stream.of("organization", "staff", "participant", "fund")
                .map(table -> jdbc.queryForList("SELECT * FROM " + table + " ORDER BY id").toString())
                .reduce("", String::concat);
    }

    private List<String> errorsOf(Path file) {
        try {
            validator.validate(reader.read(file));
            return List.of();
        } catch (SeedException e) {
            return e.errors();
        }
    }

    private static Cell cell(Workbook book, String sheet, int row, int column) {
        return book.getSheet(sheet).getRow(row).getCell(column);
    }
}
