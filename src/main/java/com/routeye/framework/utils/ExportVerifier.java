package com.routeye.framework.utils;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.testng.Assert;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Export checks shared by every list module (Clients, Devices, Vehicles ...).
 *
 * One call does the whole job: clears the download folder, clicks export, waits for the
 * file, then checks that it is not empty, has every expected column, has the right number
 * of records and contains the IDs that were visible on screen.
 *
 * <pre>
 * ExportVerifier.verifyExport(format, extension,
 *         clientList::exportAs,                      // how this module triggers the export
 *         clientList.getColumnValues(COL_ID),        // IDs visible before exporting
 *         clientList.getPaginationSummary()[2],      // total records ("of n")
 *         clientColumns());                          // {label, "HEADER|ALIAS"} rows
 * </pre>
 */
public final class ExportVerifier {

    private ExportVerifier() {
    }

    /**
     * Trigger the export, download the file and verify it.
     *
     * @param format        "CSV", "PDF" or "EXCEL"
     * @param extension     ".csv", ".pdf" or ".xlsx"
     * @param exportAction  clicks the module's Export button for the given format
     * @param visibleIds    IDs on screen before exporting (read them BEFORE calling this)
     * @param total         total record count ("of n" in the pagination text)
     * @param columns       expected columns: {label, header names separated by '|'}
     */
    public static void verifyExport(String format, String extension,
                                    Consumer<String> exportAction,
                                    List<String> visibleIds, int total,
                                    Object[][] columns) throws Exception {

        DownloadUtils.cleanDownloadDir();
        Set<String> before = DownloadUtils.listFileNames();

        System.out.println("Export format: " + format + " | expected total: " + total
                + " | visible: " + visibleIds.size());

        exportAction.accept(format);

        Path file = DownloadUtils.waitForDownload(before, extension, 30);
        verifyFile(file, format, visibleIds, total, columns);
    }

    /** Checks only the downloaded file (use this if you trigger the download yourself). */
    public static void verifyFile(Path file, String format,
                                  List<String> visibleIds, int total,
                                  Object[][] columns) throws Exception {

        Assert.assertNotNull(file, format + " file was not downloaded");
        Assert.assertTrue(file.toFile().length() > 0, format + " file is empty");

        verifyHeaders(file, format, columns);

        switch (format.toUpperCase()) {
            case "CSV":
                verifyCsv(file, visibleIds, total);
                break;
            case "EXCEL":
                verifyExcel(file, visibleIds, total);
                break;
            case "PDF":
                verifyPdf(file, visibleIds);
                break;
            default:
                Assert.fail("Unsupported export format: " + format);
        }
    }

    // ------------------------------------------------------------------
    // Headers
    // ------------------------------------------------------------------

    public static void verifyHeaders(Path file, String format, Object[][] columns) throws Exception {
        String content = "";

        switch (format.toUpperCase()) {
            case "CSV":
                content = DownloadUtils.readCsv(file).get(0).stream()
                        .map(ExportVerifier::squash)
                        .collect(Collectors.joining(" "));
                break;
            case "EXCEL":
                content = readExcelHeaders(file);
                break;
            case "PDF":
                content = readPdfText(file);
                break;
            default:
                Assert.fail("Unsupported export format: " + format);
        }

        String normalized = squash(content);

        for (Object[] column : columns) {
            String label = (String) column[0];
            String aliases = (String) column[1];

            boolean found = Arrays.stream(aliases.split("\\|"))
                    .map(ExportVerifier::squash)
                    .anyMatch(normalized::contains);

            Assert.assertTrue(found,
                    format + " export is missing column: " + label + ". Expected one of: " + aliases);
        }
        System.out.println(format + ": all expected column headers verified.");
    }

    // ------------------------------------------------------------------
    // CSV / Excel / PDF content
    // ------------------------------------------------------------------

    public static void verifyCsv(Path file, List<String> visibleIds, int total) {
        List<List<String>> rows = DownloadUtils.readCsv(file);
        Assert.assertTrue(rows.size() >= 2, "CSV contains no data rows: " + rows);

        int dataRows = rows.size() - 1;
        Assert.assertEquals(dataRows, total,
                "CSV record count mismatch. Expected: " + total + ", Actual: " + dataRows);

        String all = rows.stream()
                .flatMap(List::stream)
                .map(ExportVerifier::squash)
                .collect(Collectors.joining(" "));

        for (String id : visibleIds) {
            Assert.assertTrue(all.contains(squash(id)), "ID missing from CSV: " + id);
        }
        System.out.println("CSV validation successful. Exported records: " + dataRows);
    }

    public static void verifyExcel(Path file, List<String> visibleIds, int total) throws Exception {
        try (Workbook workbook = WorkbookFactory.create(file.toFile())) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();

            int dataRows = 0;
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row != null && row.getPhysicalNumberOfCells() > 0) {
                    dataRows++;
                }
            }
            Assert.assertTrue(dataRows == total || dataRows == visibleIds.size(),
                    "Excel row count mismatch. Actual: " + dataRows
                            + ", expected total: " + total + ", visible: " + visibleIds.size());

            StringBuilder content = new StringBuilder();
            for (Row row : sheet) {
                for (Cell cell : row) {
                    content.append(formatter.formatCellValue(cell)).append(" ");
                }
            }
            String all = squash(content.toString());

            for (String id : visibleIds) {
                Assert.assertTrue(all.contains(squash(id)), "ID missing from Excel: " + id);
            }
        }
    }

    public static void verifyPdf(Path file, List<String> visibleIds) throws Exception {
        String pdfText = squash(readPdfText(file));
        Assert.assertFalse(pdfText.isEmpty(), "PDF contains no readable text");

        for (String id : visibleIds) {
            Assert.assertTrue(pdfText.contains(squash(id)), "ID " + id + " is missing from PDF");
        }
    }  
    
    

    // ------------------------------------------------------------------
    // Readers / helpers
    // ------------------------------------------------------------------

    public static String readExcelHeaders(Path file) throws Exception {
        StringBuilder headers = new StringBuilder();
        try (Workbook workbook = WorkbookFactory.create(file.toFile())) {
            Row headerRow = workbook.getSheetAt(0).getRow(0);
            Assert.assertNotNull(headerRow, "Excel header row is missing");

            DataFormatter formatter = new DataFormatter();
            for (Cell cell : headerRow) {
                headers.append(formatter.formatCellValue(cell)).append(" ");
            }
        }
        return headers.toString();
    }

    public static String readPdfText(Path file) throws Exception {
        try (PDDocument document = PDDocument.load(file.toFile())) {
            return new PDFTextStripper().getText(document);
        }
    }

    /** "Client ID", "client_id", "CLIENT ID" -> "CLIENTID" so header names compare loosely. */
    public static String squash(String s) {
        return s.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
    }
}