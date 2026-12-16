package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.monitoring.AdvancedFilterPage;
import com.routeye.framework.pages.monitoring.MonitoringPage;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.PageWaits;
import org.openqa.selenium.NoSuchSessionException;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;

/**
 * Monitoring -> Advanced Filter (funnel button), every filter in turn:
 *
 *   sub account, connectivity (Online / Offline + date), speed, motion status (+ date),
 *   lock status, GPS status, vehicle type, device type, device model, battery level.
 *
 * One filter at a time, with the panel kept open between filters:
 *   open the panel -> clear the previous filter -> set the next one -> Save.
 * (No Save/close/reopen just to clear.) The panel is reopened only after a Save closes it.
 *
 * Downloads: by default ONLY Device model exports (CSV, XLSX and PDF). To also export after every
 * other filter, add  filter.export.each=true  to the config (one format each time, rotating
 * CSV -> XLSX -> PDF), or  filter.export.all.formats=true  for all three formats every time.
 *
 * The data is live, so nothing is compared with a fixed value. The only content checks are
 * (a) the filtered total never exceeds the unfiltered total, (b) a file arrives when exporting, and
 * (c) at the very end, after clearing everything, the list is back to the unfiltered total.
 *
 * One broken step (a changed button, a missing option) is recorded as a failure, the page is
 * reloaded to reset the filters, and the remaining steps still run. Every failure is reported
 * together at the end.
 */
public class MonitoringAdvancedFilterTest extends BaseTest {

    private static final String SUB_ACCOUNT = "IMZ Corporate Private Limited";

    // How many days before today the calendar picks
    private static final int CONNECTIVITY_DAYS_AGO = 5;
    private static final int MOTION_DAYS_AGO = 4;

    private static final String[] FORMATS = {"CSV", "XLSX", "PDF"};
    private static final Map<String, String> EXTENSIONS = Map.of("CSV", ".csv", "XLSX", ".xlsx", "PDF", ".pdf");

    private int rotatingFormat = 0;
    private int unfilteredTotal = -1;
    private boolean browserLost = false;

    @Test(description = "Monitoring: every Advanced Filter applies, exports and clears")
    public void advancedFilters() {
        ensureLoggedIn();

        MonitoringPage monitoring = new MonitoringPage(driver).open();
        AdvancedFilterPage filter = new AdvancedFilterPage(driver);
        SoftAssert soft = new SoftAssert();

        unfilteredTotal = monitoring.listTotal();
        System.out.println("[filter] unfiltered list total = " + unfilteredTotal);

        // ---- Sub account
        step(soft, monitoring, filter, "Sub account", () -> {
            filter.openFilter().selectSubAccount(SUB_ACCOUNT).save();
            applied(soft, monitoring, "Sub account = " + SUB_ACCOUNT, false);
            filter.openFilter();
            soft.assertTrue(filter.isSubAccountSelected(SUB_ACCOUNT),
                    "Sub account should still show '" + SUB_ACCOUNT + "' after reopening the filter");
            filter.clearSubAccount(SUB_ACCOUNT); // the panel stays open for the next filter
        });

        // ---- Connectivity: Online (default tab) + date
        step(soft, monitoring, filter, "Connectivity - Online", () -> {
            filter.openFilter().pickDateDaysAgo(AdvancedFilterPage.CONNECTIVITY, CONNECTIVITY_DAYS_AGO).save();
            applied(soft, monitoring, "Connectivity Online, from " + CONNECTIVITY_DAYS_AGO + " days ago", false);
        });

        // ---- Connectivity: Offline + date
        step(soft, monitoring, filter, "Connectivity - Offline", () -> {
            filter.openFilter().chooseConnectivity("Offline")
                    .pickDateDaysAgo(AdvancedFilterPage.CONNECTIVITY, CONNECTIVITY_DAYS_AGO).save();
            applied(soft, monitoring, "Connectivity Offline, from " + CONNECTIVITY_DAYS_AGO + " days ago", false);
        });

        // ---- Speed: less than 5, then greater than 5, then equal to 5 (the 5 stays typed)
        step(soft, monitoring, filter, "Speed", () -> {
            filter.openFilter().chooseSpeedMode("Less than").typeSpeed("5").save();
            applied(soft, monitoring, "Speed less than 5", false);

            filter.openFilter().chooseSpeedMode("Greater than").save();
            applied(soft, monitoring, "Speed greater than 5", false);

            filter.openFilter().chooseSpeedMode("Equal to").save();
            applied(soft, monitoring, "Speed equal to 5", false);

        });

        // ---- Motion status: Stopped + date, then Motion, then Idle (the date stays)
        step(soft, monitoring, filter, "Motion status", () -> {
            filter.openFilter().chooseMotion("Stopped")
                    .pickDateDaysAgo(AdvancedFilterPage.MOTION, MOTION_DAYS_AGO).save();
            applied(soft, monitoring, "Motion status Stopped, from " + MOTION_DAYS_AGO + " days ago", false);

            filter.openFilter().chooseMotion("Motion").save();
            applied(soft, monitoring, "Motion status Motion", false);

            filter.openFilter().chooseMotion("Idle").save();
            applied(soft, monitoring, "Motion status Idle", false);

        });

        // ---- Lock status: Locked, Unlocked, Partial
        step(soft, monitoring, filter, "Lock status", () -> {
            for (String status : new String[]{"Locked", "Unlocked", "Partial"}) {
                filter.openFilter()
                        .chooseFromDropdown(AdvancedFilterPage.LOCK, "Select lock status", null, status).save();
                applied(soft, monitoring, "Lock status " + status, false);
            }
        });

        // ---- GPS status: Fixed, Not Fixed
        step(soft, monitoring, filter, "GPS status", () -> {
            filter.openFilter().chooseGps("Fixed").save();
            applied(soft, monitoring, "GPS Fixed", false);

            filter.openFilter().chooseGps("Not Fixed").save();
            applied(soft, monitoring, "GPS Not Fixed", false);

        });

        // ---- Vehicle type: JCB
        step(soft, monitoring, filter, "Vehicle type", () -> {
            filter.openFilter()
                    .chooseFromDropdown(AdvancedFilterPage.VEHICLE_TYPE, null, "JCB", "JCB").save();
            applied(soft, monitoring, "Vehicle type JCB", false);
        });

        // ---- Device type: Iot, Lock, Tracker
        step(soft, monitoring, filter, "Device type", () -> {
            for (String type : new String[]{"Iot", "Lock", "Tracker"}) {
                filter.openFilter()
                        .chooseFromDropdown(AdvancedFilterPage.DEVICE_TYPE, "Select device type", null, type).save();
                applied(soft, monitoring, "Device type " + type, false);
            }
        });

        // ---- Device model: search 310, TRAQLOC310P, export ALL THREE formats
        step(soft, monitoring, filter, "Device model", () -> {
            filter.openFilter()
                    .chooseFromDropdown(AdvancedFilterPage.DEVICE_MODEL, "Select device model type",
                            "310", "TRAQLOC310P").save();
            applied(soft, monitoring, "Device model TRAQLOC310P", true);
        });

        // ---- Battery level: less than 50, greater than 50, equal to 50
        step(soft, monitoring, filter, "Battery level", () -> {
            filter.openFilter().chooseBatteryMode("Less than").typeBattery("50").save();
            applied(soft, monitoring, "Battery less than 50", false);

            filter.openFilter().chooseBatteryMode("Greater than").save();
            applied(soft, monitoring, "Battery greater than 50", false);

            filter.openFilter().chooseBatteryMode("Equal to").save();
            applied(soft, monitoring, "Battery equal to 50", false);

        });

        // ---- Finish: clear the last filter, apply the empty filter, list must be unfiltered again
        step(soft, monitoring, filter, "Clear everything", () -> {
            filter.save();
            assertUnfiltered(soft, monitoring, "after clearing all filters");
        });

        soft.assertAll();
    }

    // ------------------------------------------------------------------ steps

    /**
     * Runs one filter group. If anything in it throws, the failure is recorded for that group,
     * the filter panel is closed and the page is reloaded (which also removes any filter that
     * was left applied), so the next group starts clean.
     */
    private void step(SoftAssert soft, MonitoringPage monitoring, AdvancedFilterPage filter,
                      String name, Runnable body) {
        if (browserLost) {
            return; // the browser is gone - nothing else can run (already reported once)
        }
        System.out.println("[filter] ---- " + name);
        long started = System.nanoTime();
        try {
            // One filter at a time: open the panel (if not already open) and clear the previous
            // filter in it. Nothing is saved here - the group's own Save applies the new filter.
            filter.openFilter().clearAllSections();
            body.run();
            System.out.printf("[filter] %s done in %.1fs%n", name, (System.nanoTime() - started) / 1e9);
        } catch (RuntimeException e) {
            String reason = e.getMessage() == null ? e.toString() : e.getMessage().split("\\R")[0];
            if (reason.toLowerCase().contains("invalid session id") || e instanceof NoSuchSessionException) {
                browserLost = true;
                System.out.println("[filter] The browser stopped responding / closed during '" + name
                        + "'. Skipping the remaining filters.");
                soft.fail(name + ": the browser stopped responding or closed (" + reason + ")");
                return;
            }
            System.out.printf("[filter] %s FAILED after %.1fs: %s%n", name, (System.nanoTime() - started) / 1e9, reason);
            soft.fail(name + ": " + reason);
            try {
                filter.closeWithoutSaving();
                monitoring.open();
            } catch (RuntimeException recoveryProblem) {
                System.out.println("[filter] could not reload Monitoring after the failure: "
                        + recoveryProblem.getMessage());
            }
        }
    }

    /** After a filter is saved: check the total, then export. */
    private void applied(SoftAssert soft, MonitoringPage monitoring, String description, boolean allFormats) {
        int total = monitoring.listTotal();
        System.out.println("[filter] " + description + " -> list total = "
                + (total < 0 ? "(none showing)" : total));

        if (total >= 0 && unfilteredTotal >= 0) {
            soft.assertTrue(total <= unfilteredTotal, description + ": filtered total " + total
                    + " is more than the unfiltered total " + unfilteredTotal);
        }

        // by default only the filters that ask for all formats (Device model) export; filter.export.each=true exports after every filter
        boolean exportEach = Boolean.parseBoolean(ConfigReader.get("filter.export.each", "false"));
        if (!exportEach && !allFormats) {
            return;
        }

        boolean everyFormat = allFormats
                || Boolean.parseBoolean(ConfigReader.get("filter.export.all.formats", "false"));
        if (everyFormat) {
            for (String format : FORMATS) {
                exportAndCheck(soft, monitoring, description, format);
            }
        } else {
            exportAndCheck(soft, monitoring, description, FORMATS[rotatingFormat++ % FORMATS.length]);
        }
    }

    /** After a clear, the list should be back to every asset. */
    private void assertUnfiltered(SoftAssert soft, MonitoringPage monitoring, String when) {
        if (unfilteredTotal < 0) {
            return;
        }
        boolean back = PageWaits.until(driver, () -> monitoring.listTotal() == unfilteredTotal);
        soft.assertTrue(back, "List total " + when + " should be " + unfilteredTotal
                + " (unfiltered) but is " + monitoring.listTotal());
    }

    // ------------------------------------------------------------------ export

    /** Downloads the current (filtered) list in this format and checks that a file arrives. */
    private void exportAndCheck(SoftAssert soft, MonitoringPage monitoring, String description, String format) {
        String extension = EXTENSIONS.get(format);
        int waitSeconds = Integer.parseInt(ConfigReader.get("download.wait.seconds", "30"));

        DownloadUtils.clean();
        Set<String> alreadyThere = DownloadUtils.snapshot();
        long startedMillis = System.currentTimeMillis();
        long started = System.nanoTime();

        try {
            monitoring.export(format);
        } catch (RuntimeException e) {
            soft.fail(description + ": could not start the " + format + " download: " + e.getMessage());
            return;
        }

        // Chrome should save into the test's own folder...
        File file = DownloadUtils.waitForFile(Math.min(waitSeconds, 10), alreadyThere, extension);
        if (file == null) {
            // ...but on some setups it saves to the normal Downloads folder, so look there too
            long since = startedMillis - 2000;
            PageWaits.until(driver, () -> newDownloadsFile(since, extension) != null);
            file = newDownloadsFile(since, extension);
        }
        double seconds = (System.nanoTime() - started) / 1_000_000_000.0;

        if (file == null) {
            System.out.printf("[export] %s | %s: NO FILE after %.1fs (download folder: %s)%n",
                    description, format, seconds, DownloadUtils.describeDir());
            soft.fail(description + ": " + format + " download did not arrive");
        } else {
            System.out.printf("[export] %s | %s: %s (%d bytes) in %.1fs%n",
                    description, format, file.getName(), file.length(), seconds);
        }
    }

    /** The newest file with this extension that appeared in the user's normal Downloads folder since then. */
    private static File newDownloadsFile(long sinceMillis, String extension) {
        File[] files = new File(System.getProperty("user.home"), "Downloads").listFiles(f -> f.isFile()
                && f.getName().toLowerCase().endsWith(extension)
                && f.lastModified() >= sinceMillis && f.length() > 0);
        if (files == null || files.length == 0) {
            return null;
        }
        return Arrays.stream(files).max(Comparator.comparingLong(File::lastModified)).orElse(null);
    }
}