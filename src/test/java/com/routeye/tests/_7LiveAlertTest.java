package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.alerts.LiveAlertPage;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.ExportVerifier;
import org.apache.poi.ss.usermodel.*;
import org.testng.Reporter;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.nio.file.Path;
import java.util.*;

public class _7LiveAlertTest extends BaseTest {

    /** Every alert tab is exported in all three formats: {format, extension}. */
    private static final String[][] FORMATS = {{"PDF", ".pdf"}, {"EXCEL", ".xlsx"}, {"CSV", ".csv"}};

    /** Columns every export must have: {label, "HEADER|ALIAS|ALIAS"} - same format as the other modules. */
    private static Object[][] alertColumns() {
        return new Object[][]{
                {"Alert Generated Timestamp", "ALERT GENERATED TIMESTAMP|GENERATED TIMESTAMP|TIMESTAMP|ALERT TIME"},
                {"Vehicle No", "VEHICLE NO|VEHICLE NUMBER|VEHICLE"},
                {"Device IMEI", "DEVICE IMEI|IMEI"},
                {"Alert Type", "ALERT TYPE|TYPE"},
                {"Event Name", "EVENT NAME|EVENT"}
        };
    }

    /**
     * One export check: PDF and CSV go through ExportVerifier (same checks as the other modules). The Excel
     * file is checked here because its heading row is not the first row of the sheet, which ExportVerifier
     * expects. A download that did not arrive is tried once more.
     */
    private void checkExport(LiveAlertPage page, String format, String extension, List<String> ids, int total) throws Exception {
        try {
            checkExportOnce(page, format, extension, ids, total);
        } catch (Exception | AssertionError first) {
            String message = String.valueOf(first.getMessage()).toLowerCase();
            if (!(message.contains("not downloaded") || message.contains("timeout") || message.contains("timed out"))) {
                throw first;
            }
            report("Export " + format + ": the file did not arrive - trying once more");
            pause(2000);
            checkExportOnce(page, format, extension, ids, total);
        }
    }

    private void checkExportOnce(LiveAlertPage page, String format, String extension, List<String> ids, int total) throws Exception {
        if (!format.equals("EXCEL")) {
            ExportVerifier.verifyExport(format, extension, page::export, ids, total, alertColumns());
            return;
        }
        DownloadUtils.cleanDownloadDir();
        Set<String> before = DownloadUtils.listFileNames();
        System.out.println("Export format: EXCEL | expected total: " + total + " | visible: " + ids.size());
        page.export(format);
        Path file = DownloadUtils.waitForDownload(before, extension, 30);
        if (file == null) throw new AssertionError("EXCEL file was not downloaded");
        verifyAlertExcel(file, ids, total);
    }

    /** Finds the heading row (the one with "Vehicle"), checks the columns, the record count and the IDs. */
    private void verifyAlertExcel(Path file, List<String> ids, int total) throws Exception {
        try (Workbook book = WorkbookFactory.create(file.toFile())) {
            Sheet sheet = book.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            int headerRow = -1;
            StringBuilder firstRows = new StringBuilder();
            for (int i = 0; i <= Math.min(sheet.getLastRowNum(), 15) && headerRow < 0; i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                StringBuilder text = new StringBuilder();
                for (Cell cell : row) text.append(formatter.formatCellValue(cell)).append(' ');
                if (firstRows.length() < 200) firstRows.append("row ").append(i).append(": ").append(text).append("| ");
                if (ExportVerifier.squash(text.toString()).contains("VEHICLE")) headerRow = i;
            }
            if (headerRow < 0) {
                throw new AssertionError("Excel has no heading row with 'Vehicle' in its first rows: " + firstRows);
            }
            StringBuilder headings = new StringBuilder();
            for (Cell cell : sheet.getRow(headerRow)) headings.append(formatter.formatCellValue(cell)).append(' ');
            String headingText = ExportVerifier.squash(headings.toString());
            for (Object[] column : alertColumns()) {
                boolean found = Arrays.stream(((String) column[1]).split("\\|"))
                        .map(ExportVerifier::squash).anyMatch(headingText::contains);
                if (!found) {
                    throw new AssertionError("EXCEL export is missing column: " + column[0] + ". Headings: " + headings);
                }
            }
            int dataRows = 0;
            StringBuilder all = new StringBuilder();
            for (int i = headerRow + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null || row.getPhysicalNumberOfCells() == 0) continue;
                StringBuilder text = new StringBuilder();
                for (Cell cell : row) text.append(formatter.formatCellValue(cell)).append(' ');
                if (text.toString().isBlank()) continue;
                dataRows++;
                all.append(text);
            }
            String content = ExportVerifier.squash(all.toString());
            if (dataRows != total) {
                throw new AssertionError("EXCEL record count mismatch. Expected: " + total + ", Actual: " + dataRows);
            }
            for (String id : ids) {
                if (!content.contains(ExportVerifier.squash(id))) {
                    throw new AssertionError("ID missing from EXCEL: " + id);
                }
            }
            report("EXCEL: heading row " + (headerRow + 1) + ", " + dataRows + " records verified");
        }
    }

    /** Writes a line to the console AND to the TestNG report (the "Reporter Output" of the test). */
    private static void report(String line) {
        Reporter.log(line, true);
    }

    private LiveAlertPage openPage() {
        long loginStarted = System.nanoTime();
        ensureLoggedIn();
        System.out.printf("[live alert] login (BaseTest.ensureLoggedIn) took %.1fs%n", (System.nanoTime() - loginStarted) / 1e9);
        LiveAlertPage page = new LiveAlertPage(driver);
        page.open();
        return page;
    }

    // ------------------------------------------------------------------ 1. alert tabs

    @Test(priority = 1, description = "Each alert tab count matches its list and exports in PDF, EXCEL and CSV")
    public void verifyAlertCounts() throws Exception {
        LiveAlertPage page = openPage();

        Map<String, Integer> tabs = page.getTabs();
        report("Tabs: " + tabs + " | Total Alerts=" + page.getTotalAlerts());
        // Export normally holds the alerts of the open tab only. Set alerts.export.tab.only=false if the
        // product's Export is meant to hold ALL alerts; the files are then compared with Total Alerts.
        boolean tabOnly = !"false".equalsIgnoreCase(ConfigReader.get("alerts.export.tab.only", "true"));
        int total = page.getTotalAlerts();
        SoftAssert soft = new SoftAssert();
        int sum = 0;

        for (Map.Entry<String, Integer> tab : tabs.entrySet()) {
            String name = tab.getKey();
            int expected = tab.getValue();
            sum += expected;
            if (expected == 0) continue;

            long tabStarted = System.nanoTime();
            page.openTab(name, expected);
            int footer = page.footerTotal();
            soft.assertEquals(footer, expected, name + ": footer total");

            List<String> types = page.allAlertTypes();
            soft.assertEquals(types.size(), expected, name + ": rows in list");
            soft.assertTrue(types.stream().allMatch(name::equalsIgnoreCase),
                    name + ": list has other alert types");

            // IDs on screen BEFORE exporting, then the same checks as the other modules (ExportVerifier)
            List<String> visibleImeis = page.getColumnValues("Device IMEI");
            int wanted = tabOnly ? expected : total;
            StringBuilder files = new StringBuilder();
            for (String[] format : FORMATS) {
                try {
                    checkExport(page, format[0], format[1], visibleImeis, wanted);
                    files.append(format[0]).append(": ok  ");
                } catch (Exception | AssertionError e) {
                    String why = String.valueOf(e.getMessage()).split("\\R")[0];
                    files.append(format[0]).append(": FAILED  ");
                    report(name + ": " + format[0] + " FAILED - " + why);
                    soft.fail(name + ": " + format[0] + " export - " + why
                            + (tabOnly ? " (expected only this tab's " + expected + " alerts; Total Alerts is " + total + ")" : ""));
                }
            }
            report(String.format("Tab %-17s count=%-3d footer=%-3d rows=%-3d | %s| %.1fs", name, expected, footer,
                    types.size(), files, (System.nanoTime() - tabStarted) / 1e9));
        }

        report("Sum of tab counts=" + sum + " vs Total Alerts=" + total);
        soft.assertEquals(sum, total, "Sum of tabs vs Total Alerts");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ 2. counters and cards

    @Test(priority = 2, description = "Counters are shown; Non-critical and Critical cards match their lists; PDF, EXCEL, CSV export")
    public void countersAndExportFormats() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();

        Integer total = page.count(LiveAlertPage.TOTAL);
        Integer nonCritical = page.count(LiveAlertPage.NON_CRITICAL);
        Integer critical = page.count(LiveAlertPage.CRITICAL);
        report("Counters: Total=" + total + ", Non-critical=" + nonCritical + ", Critical=" + critical);
        soft.assertNotNull(total, "Total Alerts should show a number");
        soft.assertNotNull(nonCritical, "Non-critical Alerts should show a number");
        soft.assertNotNull(critical, "Critical Alerts should show a number");

        if (total != null && nonCritical != null && critical != null) {
            int other = total - nonCritical - critical;
            report("Total - Non-critical - Critical = " + other + " (alerts with another severity)");
            soft.assertTrue(nonCritical + critical <= total,
                    "Non-critical (" + nonCritical + ") + Critical (" + critical + ") is more than Total (" + total + ")");
            soft.assertEquals(page.getTabs().values().stream().mapToInt(Integer::intValue).sum(), (int) total,
                    "Sum of the alert-type tabs vs Total Alerts");

        }

        // Export holds all alerts, so the file must have Total Alerts rows; the IDs on screen must be inside it
        List<String> visibleImeis = page.getColumnValues("Device IMEI");
        for (String[] export : FORMATS) {
            try {
                checkExport(page, export[0], export[1], visibleImeis, total == null ? visibleImeis.size() : total);
                report("Export " + export[0] + ": file, columns, " + (total == null ? "?" : total) + " records and IDs verified");
            } catch (Exception | AssertionError e) {
                String why = String.valueOf(e.getMessage()).split("\\R")[0];
                report("Export " + export[0] + " FAILED - " + why);
                soft.fail("Export " + export[0] + ": " + why);
            }
        }

        // The cards filter the list of the tab that is open, so each card is compared with the sum over all tabs
        if (nonCritical != null && critical != null) {
            Map<String, Integer> tabs = page.getTabs();
            checkCardAcrossTabs(page, soft, LiveAlertPage.NON_CRITICAL, nonCritical, tabs.keySet());
            checkCardAcrossTabs(page, soft, LiveAlertPage.CRITICAL, critical, tabs.keySet());
            page.reload();
        }
        soft.assertAll();
    }

    /**
     * Clicks a card once, then opens every alert tab and adds up what the list shows. The total must equal
     * the number on the card, and every drawn row must be of that severity.
     */
    private void checkCardAcrossTabs(LiveAlertPage page, SoftAssert soft, String card, int expected, Set<String> tabNames) {
        page.reload();
        if (!page.openCard(card)) {
            soft.fail(card + ": the card was not found on the page");
            return;
        }
        int sum = 0;
        StringBuilder perTab = new StringBuilder();
        for (String tab : tabNames) {
            if (!page.selectTab(tab)) {
                soft.fail(card + ": tab '" + tab + "' was not found");
                continue;
            }
            int footer = Math.max(page.footerTotal(), 0);
            int[] rows = page.renderedSeverityRows();   // {drawn, non-critical, critical}
            sum += footer;
            perTab.append(tab).append('=').append(footer).append("  ");
            if (card.equals(LiveAlertPage.NON_CRITICAL)) {
                soft.assertEquals(rows[2], 0, card + " / " + tab + ": the list has critical rows");
            } else if (card.equals(LiveAlertPage.CRITICAL)) {
                soft.assertEquals(rows[1], 0, card + " / " + tab + ": the list has non-critical rows");
            }
        }
        report(String.format("Card %-20s number=%-3d | list over all tabs: %s| sum=%d", card, expected, perTab, sum));
        soft.assertEquals(sum, expected, card + ": the card says " + expected + " but the lists of all tabs add up to "
                + sum + " [" + perTab.toString().trim() + "]");
    }

    // ------------------------------------------------------------------ 3. search

    @Test(priority = 3, description = "Search for alert: an available IMEI is found, and clearing the search brings the list back")
    public void searchByImei() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();

        int before = page.footerTotal();
        // read first: the tab counts change while a search is applied
        Set<Integer> fullLists = new HashSet<>(page.getTabs().values());
        if (before >= 0) fullLists.add(before);
        String imei = page.anyAvailableImei(ConfigReader.get("alerts.test.imei", "789088893708"));
        page.search(imei);
        soft.assertTrue(page.waitUntilPageShows(imei, 10), "Searching " + imei + " should show it on the page");
        report("Searched " + imei + " -> footer total " + page.footerTotal() + " (was " + before + ")");

        page.search("");
        boolean back = page.waitUntilFooterShowsAny(fullLists, 10);
        report("After clearing the search the footer shows " + page.footerTotal() + " (full lists were " + fullLists + ")");
        soft.assertTrue(back, "Clearing the search should bring a full list back (one of " + fullLists
                + ") but the footer shows " + page.footerTotal());
        soft.assertAll();
    }

    @Test(priority = 3, description = "Search for alert: an IMEI that does not exist shows no alerts, clearing brings the list back")
    public void searchNoMatch() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();

        // read these first: the tab buttons are hidden while the list is empty
        Set<Integer> fullLists = new HashSet<>(page.getTabs().values());
        page.search("000000000000000");
        boolean empty = false;
        for (int i = 0; i < 20 && !empty; i++) {
            empty = page.footerTotal() <= 0;
            if (!empty) pause(500);
        }
        report("Searched a missing IMEI -> footer total " + page.footerTotal());
        soft.assertTrue(empty, "Searching a missing IMEI should show no alerts but the footer shows " + page.footerTotal());

        page.search("");
        soft.assertTrue(page.waitUntilFooterShowsAny(fullLists, 10),
                "Clearing the search should bring a full list back (one of " + fullLists + ")");
        soft.assertAll();
    }

    @Test(priority = 3, description = "Search for alert: every field of a row can be searched")
    public void searchByEveryField() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        Set<Integer> fullLists = new HashSet<>(page.getTabs().values());
        int maxFields = Integer.parseInt(ConfigReader.get("alerts.search.fields.max", "12"));

        Map<String, String> fields = page.firstRowFields();
        report("First row: " + fields);
        soft.assertFalse(fields.isEmpty(), "The table has no row to take search values from");

        int tested = 0;
        Set<String> seen = new HashSet<>();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            String value = field.getValue();
            if (tested >= maxFields || value.length() < 2 || value.length() > 60
                    || value.equalsIgnoreCase("N/A") || !value.matches(".*[A-Za-z0-9].*") || !seen.add(value)) {
                continue;
            }
            tested++;
            page.search(value);
            // wait until the list has followed the search: every drawn row contains the text
            boolean found = false;
            int others = -1;
            for (int i = 0; i < 20 && !found; i++) {
                others = page.renderedRowsWithout(value);
                found = others == 0 && page.footerTotal() > 0;
                if (!found) pause(500);
            }
            report(String.format("Search by %-28s '%s' -> footer %d, rows without the text: %d",
                    field.getKey(), value, page.footerTotal(), others));
            soft.assertTrue(found, "Searching " + field.getKey() + " '" + value + "' should find it");
            if (found) {
                soft.assertEquals(others, 0, "Searching " + field.getKey() + " '" + value
                        + "': the list has rows that do not contain it");
            }
        }
        page.search("");
        soft.assertTrue(page.waitUntilFooterShowsAny(fullLists, 10),
                "Clearing the search should bring a full list back (one of " + fullLists + ")");
        soft.assertAll();
    }

    @Test(priority = 3, description = "Rows per page 10, 25, 50, 100, All show the right number of rows")
    public void rowsPerPage() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        Map.Entry<String, Integer> biggest = biggestTab(page);
        page.openTab(biggest.getKey(), biggest.getValue());
        int total = biggest.getValue();
        report("Rows per page checked on tab " + biggest.getKey() + " (" + total + " alerts)");

        for (String option : new String[]{"10", "25", "50", "100", "all"}) {
            page.setRowsPerPage(option);
            int[] summary = page.footerSummary();
            int shown = summary == null ? -1 : summary[1] - summary[0] + 1;
            String footerText = page.footerText();
            int expectedShown = option.equals("all") ? total : Math.min(Integer.parseInt(option), total);
            int overAllPages = page.allAlertTypes().size();
            report(String.format("Rows per page %-4s -> chosen=%s, footer '%s', rows over all pages=%d (tab has %d)",
                    option, page.rowsPerPage(), footerText, overAllPages, total));
            soft.assertEquals(page.rowsPerPage(), option, "Rows per page " + option + ": the dropdown value");
            if (!option.equals("all")) {   // with All the footer may read differently
                soft.assertEquals(shown, expectedShown, "Rows per page " + option + ": rows on the first page");
            }
            soft.assertEquals(overAllPages, total, "Rows per page " + option + ": rows over all pages");
        }
        page.setRowsPerPage("50");
        soft.assertAll();
    }

    @Test(priority = 3, description = "Pagination: Next page and Previous page move through the list")
    public void pagination() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        Map.Entry<String, Integer> biggest = biggestTab(page);
        int total = biggest.getValue();
        if (total <= 10) {
            report("Pagination skipped: the biggest tab has only " + total + " alerts (needs more than 10 for 2 pages)");
            return;
        }
        page.openTab(biggest.getKey(), total);
        page.setRowsPerPage("10");
        int pages = (total + 9) / 10;
        report("Pagination on tab " + biggest.getKey() + ": " + total + " alerts, 10 per page = " + pages + " pages");

        int[] first = page.footerSummary();
        soft.assertTrue(first != null && first[0] == 1 && first[1] == 10 && first[2] == total,
                "Page 1 should show 1-10 of " + total + " but the footer is " + Arrays.toString(first));
        soft.assertFalse(page.isPageButtonEnabled("Prev"), "Previous page should be disabled on page 1");

        for (int p = 2; p <= pages; p++) {
            boolean moved = page.clickPageButton("Next page");
            int[] now = page.footerSummary();
            int from = (p - 1) * 10 + 1;
            int to = Math.min(p * 10, total);
            report("Next page -> page " + p + ": footer " + Arrays.toString(now));
            soft.assertTrue(moved, "Next page could not be clicked to reach page " + p);
            soft.assertTrue(now != null && now[0] == from && now[1] == to,
                    "Page " + p + " should show " + from + "-" + to + " of " + total + " but the footer is " + Arrays.toString(now));
        }
        soft.assertFalse(page.isPageButtonEnabled("Next page"), "Next page should be disabled on the last page");

        for (int p = pages - 1; p >= 1; p--) {
            boolean moved = page.clickPageButton("Prev");
            int[] now = page.footerSummary();
            report("Previous page -> page " + p + ": footer " + Arrays.toString(now));
            soft.assertTrue(moved, "Previous page could not be clicked to reach page " + p);
            soft.assertTrue(now != null && now[0] == (p - 1) * 10 + 1,
                    "Page " + p + " should start at " + ((p - 1) * 10 + 1) + " but the footer is " + Arrays.toString(now));
        }
        page.setRowsPerPage("50");
        soft.assertAll();
    }

    @Test(priority = 3, description = "Columns: Show All, Hide All, Reset, one column on and off, and search for columns")
    public void columnsPanel() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        List<String> original = page.columnHeaders();
        report("Table columns now: " + original);

        page.openColumns();
        List<String[]> choices = page.columnChoices();
        StringBuilder listed = new StringBuilder();
        for (String[] c : choices) listed.append(c[0]).append(c[1].equals("true") ? "(on) " : "(off) ");
        report("Columns panel lists " + choices.size() + ": " + listed);
        soft.assertFalse(choices.isEmpty(), "The Columns panel lists no columns");

        // every ticked column is a heading in the table
        for (String[] c : choices) {
            if (c[1].equals("true")) {
                soft.assertTrue(hasHeader(page.columnHeaders(), c[0]), "Column '" + c[0] + "' is ticked but not in the table");
            }
        }

        page.columnsAction("Hide All");
        int hidden = page.columnHeaders().size();
        report("Hide All -> " + hidden + " column(s) left in the table");
        soft.assertTrue(hidden < original.size(), "Hide All should leave fewer columns than " + original.size() + " but " + hidden + " remain");

        page.columnsAction("Show All");
        int shownAll = page.columnHeaders().size();
        report("Show All -> " + shownAll + " column(s) in the table");
        soft.assertTrue(shownAll >= original.size(), "Show All should show at least " + original.size() + " columns but " + shownAll + " show");

        page.columnsAction("Reset");
        List<String> afterReset = page.columnHeaders();
        report("Reset -> " + afterReset);
        soft.assertEquals(new HashSet<>(afterReset), new HashSet<>(original), "Reset should bring back the original columns");

        // one column off and on
        if (!choices.isEmpty()) {
            String name = choices.get(0)[0];
            soft.assertTrue(page.setColumn(name, false), "Column '" + name + "' was not found in the panel");
            soft.assertFalse(hasHeader(page.columnHeaders(), name), "Column '" + name + "' is unticked but still in the table");
            page.setColumn(name, true);
            soft.assertTrue(hasHeader(page.columnHeaders(), name), "Column '" + name + "' is ticked again but not in the table");
            report("Column '" + name + "' unticked and ticked again");
        }

        // search inside the panel
        String term = choices.isEmpty() ? "vehicle" : choices.get(choices.size() > 1 ? 1 : 0)[0].split(" ")[0].toLowerCase();
        page.searchColumns(term);
        List<String[]> found = page.columnChoices();
        report("Search for columns '" + term + "' -> " + found.size() + " column(s)");
        soft.assertFalse(found.isEmpty(), "Search for columns '" + term + "' found nothing");
        for (String[] c : found) {
            soft.assertTrue(c[0].toLowerCase().contains(term), "Search for columns '" + term + "' also lists '" + c[0] + "'");
        }
        page.searchColumns("");
        page.columnsAction("Reset");
        page.closeColumns();
        soft.assertAll();
    }

    private static boolean hasHeader(List<String> headers, String column) {
        for (String header : headers) {
            if (header.equalsIgnoreCase(column) || header.toLowerCase().contains(column.toLowerCase())
                    || column.toLowerCase().contains(header.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private static Map.Entry<String, Integer> biggestTab(LiveAlertPage page) {
        Map.Entry<String, Integer> biggest = null;
        for (Map.Entry<String, Integer> tab : page.getTabs().entrySet()) {
            if (biggest == null || tab.getValue() > biggest.getValue()) biggest = tab;
        }
        if (biggest == null) throw new AssertionError("No alert tabs on the page");
        return biggest;
    }

    // ------------------------------------------------------------------ 4. filters

    /** Runs after the search tests: it leaves a filter applied. */
    @Test(priority = 4, description = "Apply Filters: only IMZ Corporate Private Limited, first asset, result is checked")
    public void subAccountAndAssetFilter() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        Integer totalBefore = page.count(LiveAlertPage.TOTAL);

        page.openFilterPanel();
        pause(1500);
        page.selectOnlySubAccount("IMZ Corporate Private Limited");
        pause(1500);
        String asset = page.selectFirstAsset();
        pause(1500);
        String applied = page.confirmFilters();
        pause(3000); // so the filtered result can be seen
        checkFilterResult(page, soft, "IMZ Corporate Private Limited", asset, applied, totalBefore);
        soft.assertAll();
    }

    @Test(priority = 5, description = "Apply Filters with different sub-accounts and different assets")
    public void filtersWithDifferentData() {
        LiveAlertPage page = openPage();
        SoftAssert soft = new SoftAssert();
        int maxSubAccounts = Integer.parseInt(ConfigReader.get("alerts.filter.subaccounts", "3"));
        int maxAssets = Integer.parseInt(ConfigReader.get("alerts.filter.assets", "2"));
        Integer totalBefore = null;

        subAccounts:
        for (int s = 0; s < maxSubAccounts; s++) {
            for (int a = 0; a < maxAssets; a++) {
                page.reload();
                if (totalBefore == null) totalBefore = page.count(LiveAlertPage.TOTAL);
                page.openFilterPanel();
                pause(1000);
                String subAccount = page.selectSubAccountByIndex(s);
                if (subAccount == null) {
                    report("Sub-account #" + (s + 1) + " does not exist - no more sub-accounts to try");
                    break subAccounts;
                }
                pause(1000);
                String asset = page.selectAssetByIndex(a);
                if (asset == null) {
                    report("Sub-account '" + subAccount + "' has no asset #" + (a + 1));
                    break;
                }
                pause(1000);
                String applied = page.confirmFilters();
                pause(2500);
                checkFilterResult(page, soft, subAccount, asset, applied, totalBefore);
            }
        }
        soft.assertAll();
    }

    private void checkFilterResult(LiveAlertPage page, SoftAssert soft, String subAccount, String asset,
                                   String applied, Integer totalBefore) {
        String label = "Filter [" + subAccount + " / " + asset + "]";
        Integer totalAfter = page.count(LiveAlertPage.TOTAL);
        Integer nonCritical = page.count(LiveAlertPage.NON_CRITICAL);
        Integer critical = page.count(LiveAlertPage.CRITICAL);
        int footer = page.footerTotal();
        boolean listsAsset = footer <= 0 || page.waitUntilPageShows(asset, 5);
        report(label + ": applied with '" + applied + "' -> Total=" + totalAfter + ", Non-critical=" + nonCritical
                + ", Critical=" + critical + ", list footer=" + footer + ", asset shown in rows=" + listsAsset);

        soft.assertTrue(applied != null && !applied.isBlank(), label + ": the filter panel was not applied");
        soft.assertNotNull(totalAfter, label + ": Total Alerts should still show a number");
        if (totalBefore != null && totalAfter != null) {
            soft.assertTrue(totalAfter <= totalBefore, label + ": Total Alerts after the filter (" + totalAfter
                    + ") is more than before (" + totalBefore + ")");
        }
        soft.assertTrue(listsAsset, label + ": the list shows alerts of other assets | rows: " + page.sampleRows());
    }

    private void pause(long ms) {
        try { Thread.sleep(Long.parseLong(ConfigReader.get("alerts.visible.pause.ms", String.valueOf(ms)))); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}