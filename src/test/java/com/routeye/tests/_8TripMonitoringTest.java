package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.trip.TripMonitoringPage;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.ExportVerifier;
import com.routeye.framework.utils.UiPacer;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trip Monitoringa (/trips/trip-monitoring).
 *
 *   TC_TRIPMON_001  screen opens with the status tabs and the list
 *   TC_TRIPMON_002  every status tab's number matches the trips its list shows
 *   TC_TRIPMON_003  search by trip id finds that trip, a wrong term finds none
 *   TC_TRIPMON_004  an Active trip's card has Report / Trackplay / Share Trip / Unlock
 *   TC_TRIPMON_005  selecting an Active trip shows its LIVE INFO
 *   TC_TRIPMON_006  all detail tabs open one by one
 *   (TC_TRIPMON_007 was removed - the test stays on Trip Monitoring and never opens Trip Dashboard etc.)
 *   TC_TRIPMON_008  the refresh countdown is running
 *   TC_TRIPMON_009  Trackplay: device dropdown -> Trackplay module -> back to Trip Monitoring
 *   TC_TRIPMON_010  Report: device dropdown -> report type dialog -> Events/Distance -> back
 *   TC_TRIPMON_011  Report dialog can be cancelled
 *   TC_TRIPMON_012  clearing the search brings the list back
 *   TC_TRIPMON_015  export the trip list of every status tab (Active, Created, Cancelled, Completed, Total)
 *   TC_TRIPMON_016  export Trip Information, Alerts/Events and Reports of a trip
 *   TC_TRIPMON_013  Share Trip: copy the link, open it in a new tab, visit its 5 tabs, come back, close the
 *                   dialog with X, then Unlock: device -> Unlock -> generate OTP -> Unlock,
 *                   then Passcode: Generate passcode -> password -> Generate -> Send via SMS -> Send passcode
 *
 * NOTE: TC_TRIPMON_013 SENDS A REAL UNLOCK COMMAND to a UAT device, unless
 * config trip.unlock.send=false (then it stops at the enabled Unlock button and cancels).
 * It also SENDS A REAL PASSCODE SMS unless trip.passcode.send=false.
 * Other config: trip.otp.wait.seconds (default 60), trip.unlock.otp (typed if the button stays disabled).
 * Everything else is read-only.
 */
public class _8TripMonitoringTest extends BaseTest {

    private TripMonitoringPage trips;

    @BeforeMethod(alwaysRun = true)
    public void openTripMonitoring() {
        ensureLoggedIn();
        trips = new TripMonitoringPage(driver).openWithoutReloading();
    }

    /** The first trip on the Active tab, or a skip when there is none. */
    private String firstActiveTrip() {
        Integer active = waitForActiveCount();
        if (active == null || active == 0) {
            System.out.println("[trip monitoring] Active shows " + active + " - reloading the page once to be sure");
            trips.open();
            active = waitForActiveCount();
        }
        if (active == null || active == 0) {
            throw new SkipException("There are no Active trips to test with (Active tab shows " + active + ")");
        }
        trips.selectStatus(TripMonitoringPage.ACTIVE);
        List<String> ids = trips.tripIds();
        if (ids.isEmpty()) {
            throw new SkipException("The Active tab shows no trips");
        }
        return ids.get(0);
    }

    /** The first Active trip whose card has all these buttons; the first Active trip when none has them all. */
    private String activeTripWith(String... buttons) {
        String first = firstActiveTrip();
        for (String id : trips.tripIds()) {
            boolean all = true;
            for (String button : buttons) {
                all &= trips.cardHasButton(id, button);
            }
            if (all) {
                return id;
            }
        }
        return first;
    }

    /** The number on the Active tab, waiting up to 10 seconds for it to be more than 0. */
    private Integer waitForActiveCount() {
        Integer count = null;
        for (int i = 0; i < 20; i++) {
            count = trips.statusCount(TripMonitoringPage.ACTIVE);
            if (count != null && count > 0) {
                return count;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return count;
    }

    @Test(priority = 1, description = "TC_TRIPMON_001 Trip Monitoring opens")
    public void tripMonitoringOpens() {
        Assert.assertTrue(trips.isOpen(), "Trip Monitoring should be open: " + driver.getCurrentUrl());
        for (String tab : new String[]{TripMonitoringPage.ACTIVE, TripMonitoringPage.CREATED,
                TripMonitoringPage.CANCELLED, TripMonitoringPage.COMPLETED, TripMonitoringPage.TOTAL}) {
            Assert.assertNotNull(trips.statusCount(tab), "Status tab '" + tab + "' should show a number");
        }
        Assert.assertFalse(trips.tripIds().isEmpty(), "The list should show trips");
    }

    @Test(priority = 2, description = "TC_TRIPMON_002 status numbers match their lists")
    public void statusCountsMatchLists() {
        SoftAssert soft = new SoftAssert();
        String[] tabs = {TripMonitoringPage.ACTIVE, TripMonitoringPage.CREATED, TripMonitoringPage.CANCELLED,
                TripMonitoringPage.COMPLETED, TripMonitoringPage.TOTAL};
        for (String tab : tabs) {
            Integer count = trips.statusCount(tab);
            Assert.assertNotNull(count, "Tab '" + tab + "' should show a number");
            trips.selectStatus(tab);
            List<String> ids = trips.loadAllTrips(count);
            System.out.printf("[trip monitoring] %s says %d, list shows %d (heading \"%s\")%n",
                    tab, count, ids.size(), trips.listHeading());
            soft.assertEquals(ids.size(), (int) count,
                    tab + " tab says " + count + " trips but the list shows " + ids.size());
        }
        trips.selectStatus(TripMonitoringPage.ACTIVE);
        soft.assertAll();
    }

    @Test(priority = 3, description = "TC_TRIPMON_003 search by trip id")
    public void searchByTripId() {
        String id = firstActiveTrip();
        trips.search(id);
        Assert.assertTrue(trips.waitUntilTripsAre(java.util.Collections.singletonList(id)),
                "Searching " + id + " should leave only that trip, but the list shows " + trips.tripIds());
        trips.search("zzz-no-such-trip-999");
        Assert.assertTrue(trips.waitUntilNoTrips(), "A wrong term should show no trips: " + trips.tripIds());
        trips.search("");
        Assert.assertTrue(trips.waitUntilAnyTrips(), "Clearing the search should bring the trips back");
    }

    @Test(priority = 4, description = "TC_TRIPMON_004 an Active trip's card has its action buttons")
    public void cardHasButtons() {
        String id = firstActiveTrip();
        SoftAssert soft = new SoftAssert();
        for (String button : new String[]{"Report", "Trackplay", "Share Trip", "Unlock"}) {
            soft.assertTrue(trips.cardHasButton(id, button), "Trip " + id + " should have a '" + button + "' button");
        }
        soft.assertNotNull(trips.primaryDeviceOf(id), "Trip " + id + " should show a Primary Device ID");
        soft.assertAll();
    }

    @Test(priority = 5, description = "TC_TRIPMON_005 selecting an Active trip shows LIVE INFO")
    public void liveInfoShows() {
        String id = firstActiveTrip();
        trips.selectTrip(id);
        trips.openDetailTab(TripMonitoringPage.DETAIL_LOCATION);
        Assert.assertTrue(trips.isLiveInfoShown(), "LIVE INFO should show for active trip " + id);
        System.out.println("[trip monitoring] LIVE INFO: " + trips.liveInfoLines());
    }

    @Test(priority = 6, description = "TC_TRIPMON_006 every detail tab opens")
    public void detailTabsOpen() {
        String id = firstActiveTrip();
        trips.selectTrip(id);
        SoftAssert soft = new SoftAssert();
        String[] tabs = {TripMonitoringPage.DETAIL_LOCATION, TripMonitoringPage.DETAIL_INFORMATION,
                TripMonitoringPage.DETAIL_ALERT_CONFIG, TripMonitoringPage.DETAIL_TRACK_HISTORY,
                TripMonitoringPage.DETAIL_PAYMENTS, TripMonitoringPage.DETAIL_ALERTS,
                TripMonitoringPage.DETAIL_REPORTS};
        for (String tab : tabs) {
            try {
                List<String> before = trips.pageLines();
                trips.openDetailTab(tab);
                List<String> after = trips.pageLines();
                System.out.printf("[trip monitoring] detail tab '%s' opened (%d lines before, %d after)%n",
                        tab, before.size(), after.size());
                soft.assertTrue(trips.isOnTripMonitoringUrl(), "'" + tab + "' should stay on Trip Monitoring");
            } catch (RuntimeException e) {
                soft.fail("Detail tab '" + tab + "': " + e.getMessage());
            }
        }
        soft.assertAll();
    }

    @Test(priority = 8, description = "TC_TRIPMON_008 the refresh countdown runs")
    public void refreshCountdownRuns() {
        int first = trips.refreshSecondsLeft();
        Assert.assertTrue(first >= 0, "'Refresh In' should be showing");
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int second = trips.refreshSecondsLeft();
        Assert.assertNotEquals(second, first, "The countdown should move (" + first + "s then " + second + "s)");
    }

    @Test(priority = 9, description = "TC_TRIPMON_009 Trackplay opens from a trip and comes back")
    public void trackplayFlow() {
        String id = firstActiveTrip();
        SoftAssert soft = new SoftAssert();
        String url = trips.openTrackplayFor(id);
        System.out.println("[trip monitoring] Trackplay opened: " + url);
        Assert.assertTrue(!trips.isOnTripMonitoringUrl() || trips.reportOpenedInNewTab(),
                "Trackplay should open another module, still on " + url);
        soft.assertTrue(url.toLowerCase().contains("track"), "Trackplay address should contain 'track': " + url);
        List<String> module = trips.waitForModuleContent();
        System.out.println("[trip monitoring] Trackplay page shows " + module.size() + " lines: "
                + module.subList(0, Math.min(12, module.size())));
        soft.assertTrue(module.size() > 15, "The Trackplay module should have loaded, but shows only " + module.size() + " lines");
        trips.returnFromOtherModule();
        soft.assertTrue(trips.isOpen(), "Should be back on Trip Monitoring");
        soft.assertAll();
    }

    @Test(priority = 10, description = "TC_TRIPMON_010 Report: device -> report type -> module -> back")
    public void reportFlow() {
        String id = firstActiveTrip();
        SoftAssert soft = new SoftAssert();
        String device = trips.primaryDeviceOf(id);

        // the trip's own counts, to compare with the Events report: the Reports tab ("Showing 1-N of N") is
        // compared; the Alerts/Events tab count is only printed
        trips.selectTrip(id);
        trips.openDetailTab(TripMonitoringPage.DETAIL_ALERTS);
        System.out.println("[trip monitoring] Alerts/Events tab count (not compared): " + trips.alertCountOnTab());
        trips.openDetailTab(TripMonitoringPage.DETAIL_REPORTS);
        Integer alertsOnTrip = trips.alertCountOnTab();
        System.out.println("[trip monitoring] rows on the trip's Reports tab: " + alertsOnTrip);

        for (boolean events : new boolean[]{true, false}) {
            trips.openReportFor(id);
            Assert.assertTrue(trips.isDeviceDialogShown(), "Report should ask for a device");
            trips.selectReportDevice(device);
            trips.clickGenerateReport();
            Assert.assertTrue(trips.isReportTypeDialogShown(), "The report type dialog should show");
            String url = trips.chooseReportType(events);
            System.out.println("[trip monitoring] " + (events ? "Events" : "Distance") + " report: " + url);
            soft.assertTrue(url.toLowerCase().contains(events ? "events" : "distance"),
                    (events ? "Events" : "Distance") + " Report should open its module, but is on: " + url);
            List<String> module = trips.waitForModuleContent();
            System.out.println("[trip monitoring] " + (events ? "Events" : "Distance") + " module shows " + module.size()
                    + " lines: " + module.subList(0, Math.min(12, module.size())));
            soft.assertTrue(module.size() > 15, (events ? "Events" : "Distance")
                    + " module should have loaded, but shows only " + module.size() + " lines");
            if (events) {
                Integer inReport = trips.eventsReportCount();
                System.out.println("[trip monitoring] Events report shows " + inReport + " records (trip Reports tab: " + alertsOnTrip + ")");
                soft.assertNotNull(alertsOnTrip, "Could not read the count on the trip's Reports tab");
                soft.assertNotNull(inReport, "Could not read 'N records loaded' on the Events report");
                if (alertsOnTrip != null && inReport != null) {
                    soft.assertEquals(inReport, alertsOnTrip,
                            "Events report has " + inReport + " records but the trip's Reports tab shows " + alertsOnTrip);
                }
            }
            trips.returnFromReportModule();
            soft.assertTrue(trips.isOpen(), "Should be back on Trip Monitoring");
            trips.openWithoutReloading();
            trips.selectStatus(TripMonitoringPage.ACTIVE);
        }
        soft.assertAll();
    }

    @Test(priority = 11, description = "TC_TRIPMON_011 Report dialog can be cancelled")
    public void reportCancel() {
        String id = firstActiveTrip();
        trips.openReportFor(id);
        Assert.assertTrue(trips.isDeviceDialogShown(), "Report should ask for a device");
        Assert.assertTrue(trips.cancelReportDialog(), "Cancel should close the Report dialog");
        Assert.assertTrue(trips.isOpen(), "Should still be on Trip Monitoring");
    }

    @Test(priority = 12, description = "TC_TRIPMON_012 clearing the search brings the list back")
    public void clearSearch() {
        trips.search("zzz-no-such-trip-999");
        Assert.assertTrue(trips.waitUntilNoTrips(), "A wrong term should show no trips");
        trips.search("");
        Assert.assertTrue(trips.waitUntilAnyTrips(), "Clearing the search should bring the trips back");
    }

    @Test(priority = 13, description = "TC_TRIPMON_013 Share Trip link in a new tab, then Unlock (sends a real command unless trip.unlock.send=false)")
    public void shareTripThenUnlock() {
        String id = activeTripWith("Unlock", "Passcode");
        SoftAssert soft = new SoftAssert();

        // 1. Share Trip -> copy the link
        trips.openShareFor(id);
        Assert.assertTrue(trips.isShareDialogShown(), "The Share Trip dialog should show");
        String link = trips.shareLink();
        System.out.println("[trip monitoring] share link: " + link);
        Assert.assertTrue(link.contains("share-trip"), "The share link should contain 'share-trip': '" + link + "'");
        trips.clickCopyLink();

        // 2. Open it in another tab and visit every tab of the shared page
        String url = trips.openInNewTab(link);
        try {
            soft.assertTrue(url.contains("share-trip"), "The new tab should stay on the share link: " + url);
            soft.assertFalse(String.join(" ", trips.pageLines()).toLowerCase().contains("not found"),
                    "The shared trip page looks like an error page");
            for (String tab : new String[]{TripMonitoringPage.DETAIL_LOCATION, TripMonitoringPage.DETAIL_INFORMATION,
                    TripMonitoringPage.DETAIL_PAYMENTS, TripMonitoringPage.DETAIL_ALERTS,
                    TripMonitoringPage.DETAIL_REPORTS}) {
                try {
                    trips.openDetailTab(tab);
                    List<String> lines = trips.pageLines();
                    System.out.println("[trip monitoring] shared page tab '" + tab + "' opened, " + lines.size() + " lines");
                    UiPacer.result(driver, "Shared page: " + tab);
                } catch (RuntimeException e) {
                    soft.fail("Shared page tab '" + tab + "': " + e.getMessage());
                }
            }
        } finally {
            // 3. Back to Trip Monitoring and close the Share Trip dialog with its X
            trips.closeNewTab();
        }
        Assert.assertTrue(trips.closeShareDialog(), "The Share Trip dialog did not close with its X - not going on to Unlock");

        // 4. Unlock: device -> Unlock -> generate OTP -> Unlock
        if (!trips.cardHasButton(id, "Unlock")) {
            soft.assertAll();
            throw new SkipException("Trip " + id + " has no Unlock button");
        }
        String device = trips.primaryDeviceOf(id);
        trips.openUnlockFor(id);
        Assert.assertTrue(trips.isUnlockDeviceDialogShown(), "The 'Select device to unlock' dialog should show");
        String chosen = trips.selectReportDevice(device);
        System.out.println("[trip monitoring] unlock device: " + chosen);
        trips.clickUnlockInDeviceDialog();
        Assert.assertTrue(trips.isOtpDialogShown(), "The OTP Security Verification dialog should show");

        trips.clickGenerateOtp();
        int wait = Integer.parseInt(ConfigReader.get("trip.otp.wait.seconds", "60"));
        boolean enabled = trips.waitUntilOtpUnlockEnabled(wait);
        String otp = ConfigReader.get("trip.unlock.otp", "");
        if (!enabled && !otp.isEmpty()) {
            trips.typeOtp(otp);
            enabled = trips.waitUntilOtpUnlockEnabled(8);
        }
        if (!enabled) {
            trips.cancelUnlockDialog();
            Assert.fail("The Unlock button in the OTP dialog stayed disabled for " + wait + "s after generating the OTP.");
        }
        if ("false".equalsIgnoreCase(ConfigReader.get("trip.unlock.send", "true"))) {
            System.out.println("[trip monitoring] trip.unlock.send=false - Unlock is enabled, cancelling without sending");
            trips.cancelUnlockDialog();
            passcodeFlow(id, soft);
            soft.assertAll();
            return;
        }
        trips.clickUnlockInOtpDialog();
        soft.assertTrue(trips.waitUntilOtpDialogCloses(20), "The OTP dialog should close after Unlock");
        List<String> lines = trips.pageLines();
        System.out.println("[trip monitoring] after Unlock: " + lines.subList(0, Math.min(6, lines.size())));
        for (String line : lines) {
            String l = line.toLowerCase();
            soft.assertFalse(l.contains("fail") || l.contains("error"), "Unlock message looks like a failure: " + line);
        }
        passcodeFlow(id, soft);
        soft.assertAll();
    }

    /** Passcode: Passcode -> Generate passcode -> password -> Generate -> Send via SMS -> Send passcode. */
    private void passcodeFlow(String id, SoftAssert soft) {
        if (!trips.cardHasButton(id, "Passcode")) {
            System.out.println("[trip monitoring] trip " + id + " has no Passcode button - passcode steps skipped");
            return;
        }
        trips.openPasscodeFor(id);
        Assert.assertTrue(trips.isPasscodeDialogShown(), "The 'Trip passcode' dialog should show");
        trips.clickGeneratePasscode();
        Assert.assertTrue(trips.enterPasscodePassword(ConfigReader.get("test.password")),
                "The password box should accept the login password");
        trips.clickGenerate();
        Assert.assertTrue(trips.isPasscodeShown(), "'Your passcode' should show after Generate. Messages: "
                + trips.resultMessages());
        int digits = trips.passcodeLength();
        System.out.println("[trip monitoring] passcode generated (" + digits + " digits)");
        soft.assertTrue(digits > 0, "The generated passcode should show digits");

        if ("false".equalsIgnoreCase(ConfigReader.get("trip.passcode.send", "true"))) {
            System.out.println("[trip monitoring] trip.passcode.send=false - not sending the SMS");
        } else {
            trips.clickSendViaSms();
            trips.clickSendPasscode();
            List<String> messages = trips.resultMessages();
            System.out.println("[trip monitoring] after Send passcode: " + messages);
            for (String line : messages) {
                String l = line.toLowerCase();
                soft.assertFalse(l.contains("fail") || l.contains("error") || l.contains("invalid") || l.contains("incorrect"),
                        "Passcode message looks like a failure: " + line);
            }
        }
        trips.closePasscodeDialog();
    }

    // ------------------------------------------------------------------ exports

    @Test(priority = 15, description = "TC_TRIPMON_015 export the trip list of every status tab")
    public void exportTripListPerStatus() throws Exception {
        SoftAssert soft = new SoftAssert();
        String[] tabs = {TripMonitoringPage.ACTIVE, TripMonitoringPage.CREATED, TripMonitoringPage.CANCELLED,
                TripMonitoringPage.COMPLETED, TripMonitoringPage.TOTAL};
        for (String tab : tabs) {
            Integer count = trips.statusCount(tab);
            trips.selectStatus(tab);
            List<String> ids = trips.loadAllTrips(count);
            if (ids.isEmpty()) {
                System.out.println("[trip export] " + tab + ": no trips - nothing to export");
                continue;
            }
            System.out.println("[trip export] " + tab + ": exporting " + ids.size() + " trips");
            checkExports(soft, "list '" + tab + "'", trips::clickListExport, ids, ids.size(), tripListColumns());
        }
        trips.selectStatus(TripMonitoringPage.ACTIVE);
        soft.assertAll();
    }

    @Test(priority = 16, description = "TC_TRIPMON_016 export Trip Information, Alerts/Events and Reports of a trip")
    public void exportTripTabs() throws Exception {
        String id = firstActiveTrip();
        SoftAssert soft = new SoftAssert();
        trips.selectTrip(id);

        List<String> about = new ArrayList<>();
        String device = trips.primaryDeviceOf(id);
        if (device != null) {
            about.add(device);
        }
        Matcher vehicle = Pattern.compile("Vehicle No\\s*:\\s*(\\S+)").matcher(trips.cardText(id));
        if (vehicle.find()) {
            about.add(vehicle.group(1));
        }

        for (String tab : new String[]{TripMonitoringPage.DETAIL_INFORMATION, TripMonitoringPage.DETAIL_ALERTS,
                TripMonitoringPage.DETAIL_REPORTS}) {
            trips.openDetailTab(tab);
            Integer rows = tab.equals(TripMonitoringPage.DETAIL_INFORMATION) ? null : trips.countNowOnTab();
            if (!trips.hasTabExport()) {
                soft.fail("'" + tab + "' has no Export button");
                continue;
            }
            // Trip Information always names the trip's device and vehicle; the tables only when they have rows
            List<String> expected = tab.equals(TripMonitoringPage.DETAIL_INFORMATION) || (rows != null && rows > 0)
                    ? about : new ArrayList<>();
            System.out.println("[trip export] " + tab + ": rows on screen " + rows + ", file should contain " + expected);
            checkExports(soft, "'" + tab + "' of trip " + id, trips::clickTabExport, expected, rows, null);
        }
        soft.assertAll();
    }

    /**
     * Exports through one button. If it opens a format menu, every format in it (PDF / Excel / CSV) is exported;
     * if it downloads straight away, that one file is checked. Each file must exist, not be empty, and contain
     * every text in {@code expected}; a CSV must also have {@code rows} data rows (when rows is known).
     */
    private void checkExports(SoftAssert soft, String what, Runnable clickExport, List<String> expected, Integer rows,
                              Object[][] columns) throws Exception {
        DownloadUtils.cleanDownloadDir();
        Set<String> before = DownloadUtils.listFileNames();
        clickExport.run();
        List<String> formats = trips.exportFormatsOffered();
        System.out.println("[trip export] " + what + ": formats offered = " + (formats.isEmpty() ? "(none - direct download)" : formats));

        if (formats.isEmpty()) {
            try {
                trips.confirmExportDialog();
                Path file = waitForAnyDownload(before);
                verifyDownload(soft, what + " [direct]", file, expected, rows, columns);
            } catch (Exception | AssertionError e) {
                soft.fail(what + " [direct]: " + e);
                trips.dismissExportDialog();
            }
            return;
        }
        boolean first = true;
        for (String format : formats) {
            try {
                if (!first) {
                    DownloadUtils.cleanDownloadDir();
                    before = DownloadUtils.listFileNames();
                    clickExport.run();
                    trips.exportFormatsOffered();
                }
                first = false;
                trips.clickExportFormat(format);
                trips.confirmExportDialog();
                Path file = waitForAnyDownload(before);
                verifyDownload(soft, what + " [" + format + "]", file, expected, rows, columns);
            } catch (Exception | AssertionError e) {
                System.out.println("[trip export] " + what + " [" + format + "] failed: " + e);
                soft.fail(what + " [" + format + "]: " + e);
                trips.dismissExportDialog();
                first = false;
            }
        }
    }

    /** The newly downloaded .pdf / .xlsx / .csv file (waits up to 40 seconds), or null. */
    private Path waitForAnyDownload(Set<String> before) throws Exception {
        long end = System.currentTimeMillis() + 40000;
        while (System.currentTimeMillis() < end) {
            for (String ext : new String[]{".pdf", ".xlsx", ".csv", ".xls"}) {
                Path file = DownloadUtils.waitForDownload(before, ext, 1);
                if (file != null) {
                    return file;
                }
            }
        }
        return null;
    }

    /** Columns the trip list export must have: {label, "HEADER|ALIAS"} - add more once the headings are known. */
    private static Object[][] tripListColumns() {
        return new Object[][]{
                {"Trip ID", "TRIP ID|TRIPID|TRIP"}
        };
    }

    /** Prints the first row / first lines of the file, so the real column headings can be seen in the console. */
    private void printHeadings(String what, Path file) {
        try {
            String name = file.getFileName().toString().toLowerCase();
            String heading;
            if (name.endsWith(".csv")) {
                List<String> lines = Files.readAllLines(file);
                heading = lines.isEmpty() ? "(empty)" : lines.get(0);
            } else if (name.endsWith(".pdf")) {
                String text = ExportVerifier.readPdfText(file);
                heading = text.length() > 300 ? text.substring(0, 300).replaceAll("\\s+", " ") : text;
            } else {
                heading = ExportVerifier.readExcelHeaders(file);
            }
            System.out.println("[trip export] " + what + " headings: " + heading);
        } catch (Exception | AssertionError e) {
            System.out.println("[trip export] " + what + " headings could not be read: " + e.getMessage());
        }
    }

    private void verifyDownload(SoftAssert soft, String what, Path file, List<String> expected, Integer rows,
                                Object[][] columns) throws Exception {
        if (file == null) {
            soft.fail(what + ": no file was downloaded");
            return;
        }
        String name = file.getFileName().toString().toLowerCase();
        long size = Files.size(file);
        System.out.println("[trip export] " + what + " -> " + file.getFileName() + " (" + size + " bytes)");
        soft.assertTrue(size > 0, what + ": the file is empty");
        printHeadings(what, file);

        if (columns != null && rows != null) {
            // the shared checks: columns, record count and every visible id (same as the other modules)
            String format = name.endsWith(".pdf") ? "PDF" : name.endsWith(".csv") ? "CSV" : "EXCEL";
            try {
                ExportVerifier.verifyFile(file, format, expected, rows, columns);
            } catch (AssertionError | Exception e) {
                soft.fail(what + ": " + e.getMessage());
            }
            return;
        }

        String text;
        int dataRows = -1;
        if (name.endsWith(".pdf")) {
            text = ExportVerifier.readPdfText(file);
        } else if (name.endsWith(".csv")) {
            List<String> lines = Files.readAllLines(file);
            text = String.join(" ", lines);
            dataRows = (int) lines.stream().filter(l -> !l.trim().isEmpty()).count() - 1;
        } else {
            StringBuilder all = new StringBuilder();
            DataFormatter formatter = new DataFormatter();
            try (Workbook book = WorkbookFactory.create(file.toFile())) {
                Sheet sheet = book.getSheetAt(0);
                for (Row row : sheet) {
                    for (Cell cell : row) {
                        all.append(formatter.formatCellValue(cell)).append(' ');
                    }
                }
            }
            text = all.toString();
        }
        String squashed = ExportVerifier.squash(text);
        List<String> missing = new ArrayList<>();
        for (String value : expected) {
            if (!squashed.contains(ExportVerifier.squash(value))) {
                missing.add(value);
            }
        }
        soft.assertTrue(missing.isEmpty(), what + ": the file is missing " + missing);
        if (rows != null && dataRows >= 0) {
            soft.assertEquals(dataRows, (int) rows, what + ": CSV has " + dataRows + " data rows but the screen shows " + rows);
        }
    }
}