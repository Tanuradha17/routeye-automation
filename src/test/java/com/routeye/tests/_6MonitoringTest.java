package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.monitoring.AdvancedFilterPage;
import com.routeye.framework.pages.monitoring.CommandPage;
import com.routeye.framework.pages.monitoring.MonitoringPage;
import com.routeye.framework.pages.monitoring.TrackplayPage;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.FileContent;
import com.routeye.framework.utils.PageWaits;
import com.routeye.framework.utils.UiPacer;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * MONITORING - every Monitoring test case, in one class.
 *
 *   TC_MON_001 - 005   Status chips, pagination, search
 *   TC_MON_101 - 108   Asset Details, Live Tracking, Trackplay, Send Command, passcode
 *   TC_MON_301         Download the asset list (CSV / XLSX / PDF)
 *   TC_MON_201 - 210   Advanced Filter, one case per filter
 *
 * Steps and expected results for each id: docs/MONITORING_TEST_CASES.md
 *
 * Every case is independent. Before each one the page is put in a known state: Monitoring, first page,
 * search empty, All Devices selected, no side panel open. Filter cases (group "filter") get a freshly
 * RELOADED page, because a reload also removes any filter left applied.
 *
 * Run part of it with groups: smoke, chips, pagination, search, asset-details, live-tracking, trackplay,
 * command, passcode, filter, export. Group "real-command" (TC_MON_108) sends REAL commands to a device.
 *
 * The numbers on this page are LIVE, so nothing is compared with a fixed value.
 *
 * Live Tracking, Trackplay and Send Command are INSIDE the Asset Details panel on the right, so every
 * case that uses one of them selects an asset first.
 *
 * Downloads: only TC_MON_209 and TC_MON_301 export by default. Add filter.export.each=true to config.properties
 * to also export after every other filter (one format each time, rotating), or filter.export.all.formats=true
 * for all three formats every time.
 */
public class _6MonitoringTest extends BaseTest {

    private static final int PAGE_SIZE = 10;
    private static final String UNKNOWN_IMEI = "000000000000001";

    private static final String SUB_ACCOUNT = "IMZ Corporate Private Limited";

    // How many days before today the calendar picks
    private static final int CONNECTIVITY_DAYS_AGO = 5;
    private static final int MOTION_DAYS_AGO = 4;

    private static final String[] FORMATS = {"CSV", "XLSX", "PDF"};
    private static final Map<String, String> EXTENSIONS = Map.of("CSV", ".csv", "XLSX", ".xlsx", "PDF", ".pdf");

    private MonitoringPage monitoring;
    private AdvancedFilterPage filter;
    private int unfilteredTotal;
    private boolean filterBaselineReady = false;
    private int rotatingFormat = 0;

    private static boolean isFilterCase(Method method) {
        Test test = method.getAnnotation(Test.class);
        return test != null && Arrays.asList(test.groups()).contains("filter");
    }

    /**
     * Puts the page in a known state before every case. The page is NOT reloaded between filter cases: each
     * filter case clears its own filter at the end (and checks the list is back to every asset), so the next
     * one starts clean. The only reload is ONE at the first filter case of the run, to start with no filter
     * applied and to note how many assets there are without a filter; plus one after a filter case that FAILED
     * (see resetAfterFailedFilterCase), because it may have left a filter applied.
     */
    @BeforeMethod(alwaysRun = true)
    public void openMonitoring(Method method) {
        ensureLoggedIn();
        if (isFilterCase(method) && !filterBaselineReady) {
            monitoring = new MonitoringPage(driver).open();
            unfilteredTotal = monitoring.listTotal();
            filterBaselineReady = true;
            System.out.println("[filter] unfiltered list total = " + unfilteredTotal);
        } else {
            monitoring = new MonitoringPage(driver).openWithoutReloading();
        }
        filter = new AdvancedFilterPage(driver);
    }

    /** A filter case that failed may have left its filter applied: reload once so the next case starts clean. */
    @AfterMethod(alwaysRun = true)
    public void resetAfterFailedFilterCase(ITestResult result) {
        boolean filterCase = Arrays.asList(result.getMethod().getGroups()).contains("filter");
        if (filterCase && !result.isSuccess()) {
            try {
                System.out.println("[filter] the case did not pass - reloading Monitoring so no filter is left applied");
                new MonitoringPage(driver).open();
            } catch (RuntimeException e) {
                System.out.println("[filter] could not reload after the failed case: " + e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ TC_MON_001

    @Test(priority = 1, groups = {"monitoring", "chips", "smoke"},
            description = "TC_MON_001 | Status chips add up: Online + Offline = All Devices = list total")
    public void statusChipsAddUp() {
        step("Read the counts on the All Devices, Online and Offline chips");
        Integer all = monitoring.chipCount(MonitoringPage.ALL_DEVICES);
        Integer online = monitoring.chipCount(MonitoringPage.ONLINE);
        Integer offline = monitoring.chipCount(MonitoringPage.OFFLINE);
        Assert.assertNotNull(all, "The All Devices chip should show a count");
        Assert.assertNotNull(online, "The Online chip should show a count");
        Assert.assertNotNull(offline, "The Offline chip should show a count");
        System.out.printf("[monitoring] All Devices=%d, Online=%d, Offline=%d%n", all, online, offline);

        SoftAssert soft = new SoftAssert();
        soft.assertEquals(online + offline, (int) all, "Online (" + online + ") + Offline (" + offline
                + ") should equal All Devices (" + all + ")");
        soft.assertEquals(monitoring.listTotal(), (int) all,
                "The total in the list's page text should equal the All Devices chip");
        showResult("Online " + online + " + Offline " + offline + " = All Devices " + all);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_002

    /** The chips in the order they appear on the page, left to right (after All Devices). */
    private static final String[] STATUS_CHIPS = {
            MonitoringPage.ONLINE, MonitoringPage.OFFLINE, MonitoringPage.MOTION,
            MonitoringPage.HALT, MonitoringPage.IDLE, MonitoringPage.SEAL, MonitoringPage.UNSEAL
    };

    @Test(priority = 2, groups = {"monitoring", "chips", "regression"},
            description = "TC_MON_002 | Each status chip becomes selected and filters the list to its count; All Devices again at the end")
    public void statusChipsFilterTheList() {
        Integer all = monitoring.chipCount(MonitoringPage.ALL_DEVICES);
        Assert.assertNotNull(all, "The All Devices chip should show a count");
        SoftAssert soft = new SoftAssert();

        step("Start on All Devices (" + all + " assets), then go through the chips one after another");
        for (String chip : STATUS_CHIPS) {
            step("Next chip: " + chip);
            soft.assertTrue(monitoring.selectChip(chip), chip + " chip should become selected");

            // Motion and Idle show a number only when they have assets. When a chip shows one, the list must match it.
            Integer count = monitoring.chipCount(chip);
            if (count == null) {
                System.out.println("[monitoring] " + chip + " chip shows no number - only its selection is checked");
            } else {
                soft.assertTrue(monitoring.waitUntilListTotalIs(count),
                        "After clicking " + chip + " the list total should be " + count
                                + " but is " + monitoring.listTotal());
            }
        }

        step("All chips checked - back to All Devices");
        soft.assertTrue(monitoring.selectChip(MonitoringPage.ALL_DEVICES), "All Devices chip should become selected");
        soft.assertTrue(monitoring.waitUntilListTotalIs(all),
                "Going back to All Devices should show all " + all + " assets again");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_003

    @Test(priority = 3, groups = {"monitoring", "pagination", "regression"},
            description = "TC_MON_003 | Pagination: next page starts at row 11, previous page returns to row 1")
    public void paginationNextAndPrevious() {
        int total = monitoring.listTotal();
        Assert.assertTrue(total > 0, "The list's page text (\"1-10 of N\") should be showing");
        if (total <= PAGE_SIZE) {
            throw new SkipException("Only " + total + " assets - everything fits on one page, nothing to paginate");
        }

        List<String> firstPage = monitoring.cardImeis();
        Assert.assertFalse(firstPage.isEmpty(), "Page 1 should show assets");
        SoftAssert soft = new SoftAssert();
        soft.assertFalse(monitoring.isPreviousPageEnabled(), "Previous page should be disabled on page 1");

        step("Go to page 2");
        monitoring.goToNextPage();
        soft.assertTrue(monitoring.waitUntilPageStartsAt(PAGE_SIZE + 1), "Page 2 should start at row " + (PAGE_SIZE + 1));
        int[] summary = monitoring.paginationSummary();
        if (summary != null) {
            soft.assertEquals(summary[1], Math.min(2 * PAGE_SIZE, total), "Page 2 should end at the right row");
        }
        List<String> secondPage = monitoring.cardImeis();
        soft.assertFalse(secondPage.isEmpty(), "Page 2 should show assets");
        if (!secondPage.isEmpty()) {
            soft.assertNotEquals(secondPage.get(0), firstPage.get(0), "Page 2 should start with a different asset than page 1");
        }

        step("Go back to page 1");
        monitoring.goToPreviousPage();
        soft.assertTrue(monitoring.waitUntilPageStartsAt(1), "Going back should return to row 1");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_004

    @Test(priority = 4, groups = {"monitoring", "search", "regression"},
            description = "TC_MON_004 | Search by a valid IMEI shows only that asset; clearing the search brings every asset back")
    public void searchByValidImei() {
        Integer all = monitoring.chipCount(MonitoringPage.ALL_DEVICES);
        Assert.assertNotNull(all, "The All Devices chip should show a count");
        List<String> firstPage = monitoring.cardImeis();
        Assert.assertTrue(firstPage.size() >= 2, "The list should show at least 2 assets, but shows " + firstPage.size());
        String wanted = firstPage.get(0);
        String other = firstPage.get(1);

        SoftAssert soft = new SoftAssert();
        step("Search for IMEI " + wanted);
        monitoring.search(wanted);
        soft.assertTrue(monitoring.waitUntilCardsContain(wanted), "Searching " + wanted + " should show that asset");
        soft.assertTrue(monitoring.waitUntilCardsExclude(other), "Searching " + wanted + " should hide asset " + other);
        showResult("Only " + wanted + " is listed");

        step("Clear the search");
        monitoring.search("");
        soft.assertTrue(monitoring.waitUntilListTotalIs(all), "Clearing the search should bring back all " + all + " assets");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_005

    @Test(priority = 5, groups = {"monitoring", "search", "negative", "regression"},
            description = "TC_MON_005 | Search by an IMEI that does not exist shows no assets; clearing brings every asset back")
    public void searchByUnknownImeiShowsNoAssets() {
        Integer all = monitoring.chipCount(MonitoringPage.ALL_DEVICES);
        Assert.assertNotNull(all, "The All Devices chip should show a count");

        SoftAssert soft = new SoftAssert();
        step("Search for an IMEI that no asset has: " + UNKNOWN_IMEI);
        monitoring.search(UNKNOWN_IMEI);
        soft.assertTrue(monitoring.waitUntilNoCards(), "No asset card should be listed for IMEI " + UNKNOWN_IMEI
                + " but these are: " + monitoring.cardImeis());
        showResult("No assets listed for " + UNKNOWN_IMEI);

        step("Clear the search");
        monitoring.search("");
        soft.assertTrue(monitoring.waitUntilListTotalIs(all), "Clearing the search should bring back all " + all + " assets");
        soft.assertAll();
    }

    /** The first asset in the list. */
    private String firstAssetImei() {
        List<String> imeis = monitoring.cardImeis();
        Assert.assertFalse(imeis.isEmpty(), "Monitoring should list at least one asset");
        return imeis.get(0);
    }

    /** Password of the user the tests log in as. The passcode form asks for exactly this password. */
    private static String loginPassword() {
        return ConfigReader.get("test.password");
    }

    /** The device the Send Command cases use. Override with monitoring.test.imei in config.properties. */
    private static String commandTestImei() {
        return ConfigReader.get("monitoring.test.imei", "789088893708");
    }

    /** Searches for the command test device, selects it and opens its command page. */
    private CommandPage openCommandPage() {
        String imei = commandTestImei();
        step("Search for the command test device " + imei);
        monitoring.search(imei);
        Assert.assertTrue(monitoring.waitUntilCardsContain(imei),
                "Asset " + imei + " should be in the Monitoring list for this login and environment");
        monitoring.selectAsset(imei);
        return monitoring.openSendCommand();
    }

    private static boolean mentions(List<String> lines, String... words) {
        return lines.stream().anyMatch(line -> {
            String text = line.toLowerCase();
            for (String word : words) {
                if (text.contains(word)) {
                    return true;
                }
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ TC_MON_101

    @Test(priority = 11, groups = {"monitoring", "asset-details", "smoke"},
            description = "TC_MON_101 | Selecting an asset highlights its card and opens the Asset Details panel")
    public void selectingAnAssetOpensItsDetails() {
        String imei = firstAssetImei();
        monitoring.selectAsset(imei);

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(monitoring.isAssetCardSelected(imei), "The card for " + imei + " should be highlighted");
        soft.assertTrue(monitoring.isTextShown("Asset Status"), "Asset Info tab should show Asset Status");
        soft.assertTrue(monitoring.isTextShown("Location Info"), "Asset Info tab should show Location Info");
        showResult("Asset Details shows Asset Status and Location Info for " + imei);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_102

    @Test(priority = 12, groups = {"monitoring", "asset-details", "regression"},
            description = "TC_MON_102 | Asset Alerts tab replaces the Asset Info sections; Asset Info brings them back")
    public void assetInfoAndAlertsTabsSwitch() {
        monitoring.selectAsset(firstAssetImei());
        SoftAssert soft = new SoftAssert();

        monitoring.openAssetAlertsTab();
        soft.assertTrue(monitoring.isTextHidden("Asset Status"), "Asset Alerts tab should hide Asset Status");
        showResult("Asset Alerts tab is showing");

        monitoring.openAssetInfoTab();
        soft.assertTrue(monitoring.isTextShown("Asset Status"), "Asset Info tab should show Asset Status again");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_103

    @Test(priority = 13, groups = {"monitoring", "asset-details", "live-tracking", "regression"},
            description = "TC_MON_103 | Live Tracking is not available until an asset is selected, then it is in Asset Details")
    public void liveTrackingNeedsASelectedAsset() {
        SoftAssert soft = new SoftAssert();

        step("Before selecting any asset: the Live Tracking button must not be on screen");
        soft.assertFalse(monitoring.isAssetDetailsOpen(), "Precondition: no Asset Details panel should be open");
        soft.assertFalse(monitoring.isLiveTrackingButtonShown(),
                "Live Tracking should not be available before an asset is selected");

        String imei = firstAssetImei();
        monitoring.selectAsset(imei);

        step("After selecting " + imei + ": the Live Tracking button must be in the Asset Details panel");
        soft.assertTrue(monitoring.waitUntilLiveTrackingButtonShown(),
                "Live Tracking button should be shown in Asset Details once " + imei + " is selected");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_104

    @Test(priority = 14, groups = {"monitoring", "asset-details", "live-tracking", "regression"},
            description = "TC_MON_104 | Live Tracking (from Asset Details) opens the live tracking module; Back returns to Monitoring")
    public void liveTrackingRedirect() {
        String imei = firstAssetImei();
        monitoring.selectAsset(imei);   // the Live Tracking button only exists once an asset is selected

        monitoring.openLiveTracking();

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(monitoring.hasLeftMonitoring(), "Live Tracking should leave the Monitoring page");
        System.out.println("[live tracking] opened: " + monitoring.getCurrentUrl());
        UiPacer.watch(driver, "Live Tracking is open for " + imei, 5000);

        step("Browser Back to Monitoring");
        monitoring.goBack();
        soft.assertTrue(monitoring.isOpen(), "Browser Back should return to Monitoring");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_105

    @Test(priority = 15, groups = {"monitoring", "asset-details", "trackplay", "regression"},
            description = "TC_MON_105 | Trackplay opens pre-searched for the selected asset; Back returns to Monitoring")
    public void trackplayRedirectAndBack() {
        String imei = firstAssetImei();
        monitoring.selectAsset(imei);

        TrackplayPage trackplay = monitoring.openTrackplay();

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(trackplay.isOpen(), "The URL should be the Trackplay module: " + monitoring.getCurrentUrl());
        // Wait for Trackplay to fill in the IMEI, then load the track and let it draw for a few seconds
        boolean prefilled = trackplay.waitUntilSearchingFor(imei, 30);
        if (!prefilled) {
            System.out.println("[trackplay] IMEI not found. Values in the page's input boxes: "
                    + trackplay.inputValues() + "; page: " + monitoring.getCurrentUrl());
        }
        soft.assertTrue(prefilled, "Trackplay should open pre-searched for IMEI " + imei);

        try {
            trackplay.loadTrack();
            UiPacer.watch(driver, "Track for " + imei + " is drawing", 6000);
        } catch (RuntimeException e) {
            soft.fail("Could not click Load Track: " + e.getMessage());
        }

        trackplay.clickBack();
        soft.assertTrue(monitoring.isOpen(), "Back should return to Monitoring: " + monitoring.getCurrentUrl());
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_106

    @Test(priority = 16, groups = {"monitoring", "command", "regression"},
            description = "TC_MON_106 | Send Command opens the command page with its options (nothing is sent)")
    public void sendCommandPageOpens() {
        CommandPage command = openCommandPage();

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(command.isOpen(), "The command page should open with the command dropdown");
        soft.assertEquals(command.commandOptions(), List.of("Select a command", "Lock", "Unlock", "Restart"),
                "Command dropdown options");
        soft.assertFalse(command.isSendCommandEnabled(), "Send Command should be disabled until a command is chosen");

        command.selectCommand("Unlock"); // choosing an option sends nothing
        soft.assertTrue(command.waitUntilSendCommandEnabled(), "Send Command should enable once a command is chosen");
        showResult("Send Command is enabled after choosing Unlock - NOT clicked");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_107

    @Test(priority = 17, groups = {"monitoring", "command", "passcode", "negative", "regression"},
            description = "TC_MON_107 | Generate Passcode: the correct password generates a passcode; after closing it with the cross, a wrong password is rejected")
    public void passcodeCorrectPasswordThenWrongPassword() {
        CommandPage command = openCommandPage();
        step("Choose the Unlock command (Send Command is never clicked in this case)");
        command.selectCommand("Unlock");
        SoftAssert soft = new SoftAssert();

        // ---- Part A: Generate Passcode -> the password box -> the correct password -> Generate
        step("PART A - Generate Passcode with the CORRECT password");
        List<String> appeared = command.generatePasscode(loginPassword());
        System.out.println("[passcode] text that appeared after Generate (correct password): " + appeared);
        soft.assertFalse(appeared.isEmpty(), "Something should appear after Generate (the passcode)");
        soft.assertFalse(mentions(appeared, "incorrect password"),
                "The logged-in user's password should not be rejected: " + appeared);
        soft.assertFalse(command.isIncorrectPasswordMessageShownNow(),
                "No \"Incorrect password\" message should be showing after the correct password");

        // ---- Part B: close the passcode with its cross (x), Generate Passcode again, then a WRONG password
        step("PART B - close the generated passcode with the cross (x) button");
        if (!command.closePasscodeWithCross()) {
            System.out.println("[passcode] no cross (x) button was found next to the passcode - continuing without it");
        }
        if (!command.tryOpenPasscodeForm(5)) {
            step("The passcode form did not come back on this page - opening the command page again for PART B");
            monitoring = new MonitoringPage(driver).openWithoutReloading();
            command = openCommandPage();
            command.selectCommand("Unlock");
        }
        step("PART B - click Generate Passcode again and try a WRONG password");
        command.requestPasscode("wrong-password-" + System.currentTimeMillis());
        soft.assertTrue(command.isIncorrectPasswordMessageShown(),
                "A wrong password should show \"Incorrect password. Please try again\"");
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_108

    @Test(priority = 18, groups = {"monitoring", "command", "real-command"},
            description = "TC_MON_108 | Send Unlock, then Lock, to the command test device (REAL commands); the bell then shows both alerts")
    public void sendUnlockThenLockCommand() {
        CommandPage command = openCommandPage();
        SoftAssert soft = new SoftAssert();

        for (String name : new String[]{"Unlock", "Lock"}) {
            if (!command.isOpenWithin(3)) {
                step("The page moved on after the previous command - opening the command page again");
                monitoring = new MonitoringPage(driver).openWithoutReloading();
                command = openCommandPage();
            }
            List<String> appeared = new ArrayList<>();
            // The app refuses a new command while the previous one is still queued for the device
            // ("A command is already queued for IMEI ..."), so wait a little and try again.
            for (int attempt = 1; attempt <= 6; attempt++) {
                command.selectCommand(name);
                soft.assertTrue(command.waitUntilSendCommandEnabled(),
                        "Send Command should enable once " + name + " is chosen");

                // clicks Send Command, then Yes, Confirm in the "Are you sure..." dialog
                appeared = command.sendCommand(name);
                System.out.println("[send command] " + name + " sent to " + commandTestImei()
                        + " (attempt " + attempt + "). Text that appeared: " + appeared);
                if (!mentions(appeared, "already queued")) {
                    break;
                }
                if (attempt == 6) {
                    soft.fail(name + " could not be sent: a previous command stayed queued for 50 seconds: " + appeared);
                } else {
                    UiPacer.waitFor(driver, "A command is still queued for the device - waiting 10 seconds", 10000);
                }
            }
            soft.assertFalse(mentions(appeared, "fail", "error"), name + " command was rejected: " + appeared);
            soft.assertTrue(mentions(appeared, "success"), name + " was NOT confirmed as sent: the app never showed "
                    + "\"sent successfully\" within 20 seconds. Text that appeared: " + appeared);

            UiPacer.waitFor(driver, name + " sent - giving the device a moment before the next command", 5000);
        }

        // ---- both commands are sent: the bell should now hold an Unlock alert and a Lock alert.
        // The bell is a LIVE feed ("Listening for live alerts"): it starts empty when the page loads and lists the
        // alerts that arrive while the page is open - so everything in it now came from these commands, and the page
        // must not be reloaded between sending the commands and looking at the bell.
        step("Both commands sent - click the bell and look for the Unlock and Lock alerts");
        checkLockAndUnlockAlerts(soft);
        soft.assertAll();
    }

    // "unlock" / "lock" as words of their own: "Unlocked" counts as unlock, "Locked" as lock, "block" as neither.
    // The app also names these alerts "Unseal Initiated" / "Seal Initiated" (its Seal / Unseal terms).
    private static final Pattern UNLOCK_WORD = Pattern.compile("(?<![a-z])unlock|unseal initiated", Pattern.CASE_INSENSITIVE);
    private static final Pattern LOCK_WORD = Pattern.compile("(?<![a-z])lock|(?<![a-z])seal initiated", Pattern.CASE_INSENSITIVE);

    /**
     * Opens the bell and waits for an Unlock alert and a Lock alert. The device has to carry out each command and
     * report back (an Unlock command can arrive while the shackle is still physically locked; the Lock command then
     * locks it), so the alerts can take a while: the bell is checked again every 10 seconds, for up to
     * alert.wait.seconds (config.properties, default 90).
     */
    private void checkLockAndUnlockAlerts(SoftAssert soft) {
        int waitSeconds = Integer.parseInt(ConfigReader.get("alert.wait.seconds", "90"));
        long end = System.currentTimeMillis() + waitSeconds * 1000L;
        boolean gotUnlock = false;
        boolean gotLock = false;
        List<String> fresh = new ArrayList<>();
        do {
            fresh = monitoring.openNotifications().stream()
                    .filter(line -> !line.toLowerCase().contains("sent successfully"))
                    .collect(Collectors.toList());
            gotUnlock = fresh.stream().anyMatch(line -> UNLOCK_WORD.matcher(line).find());
            gotLock = fresh.stream().anyMatch(line -> LOCK_WORD.matcher(line).find());
            System.out.println("[alerts] new in the bell: " + fresh + " | Unlock alert: " + gotUnlock
                    + ", Lock alert: " + gotLock);
            if (gotUnlock && gotLock) {
                break;
            }
            monitoring.closeNotifications();
            UiPacer.waitFor(driver, "Alerts not all in yet (Unlock: " + gotUnlock + ", Lock: " + gotLock
                    + ") - checking the bell again in 10 seconds", 10000);
        } while (System.currentTimeMillis() < end);

        showResult("Unlock alert received: " + gotUnlock + " | Lock alert received: " + gotLock);
        monitoring.closeNotifications();
        soft.assertTrue(gotUnlock, "No new Unlock alert appeared in the bell within " + waitSeconds
                + "s. New lines in the bell: " + fresh);
        soft.assertTrue(gotLock, "No new Lock alert appeared in the bell within " + waitSeconds
                + "s. New lines in the bell: " + fresh);
    }

    // ------------------------------------------------------------------ TC_MON_301

    @DataProvider(name = "exportFormats")
    public Object[][] exportFormats() {
        return new Object[][]{{"CSV", ".csv"}, {"XLSX", ".xlsx"}, {"PDF", ".pdf"}};
    }

    @Test(priority = 21, groups = {"monitoring", "export", "regression"}, dataProvider = "exportFormats",
            description = "TC_MON_301 | Download the asset list (CSV / XLSX / PDF): the file arrives and contains the listed assets")
    public void exportContainsTheListedAssets(String format, String extension) {
        // The file should contain the assets the list is showing
        List<String> listed = monitoring.cardImeis();
        Assert.assertFalse(listed.isEmpty(), "Monitoring should list at least one asset");
        String[] expectedImeis = listed.subList(0, Math.min(3, listed.size())).toArray(new String[0]);

        int waitSeconds = Integer.parseInt(ConfigReader.get("download.wait.seconds", "30"));
        SoftAssert soft = new SoftAssert();

        DownloadUtils.clean();
        Set<String> alreadyThere = DownloadUtils.snapshot();
        long startedMillis = System.currentTimeMillis();
        long started = System.nanoTime();

        step("Download the list as " + format);
        monitoring.export(format);

        // Chrome should save into the test's own folder...
        File file = DownloadUtils.waitForFile(5, alreadyThere, extension);
        if (file == null) {
            // ...but on some setups it saves to the normal Downloads folder, so look there too
            long since = startedMillis - 2000;
            PageWaits.until(driver, () -> newDownloadsFile(since, extension) != null);
            file = newDownloadsFile(since, extension);
            if (file != null) {
                System.out.println("[export] " + format + ": found in your normal Downloads folder, "
                        + "so Chrome is not using the test folder (see DriverFactory download settings)");
            }
        }
        double seconds = (System.nanoTime() - started) / 1_000_000_000.0;

        if (file == null) {
            System.out.printf("[export] %s: NO FILE after %.1fs.%n", format, seconds);
            System.out.println("[export]   test download folder : " + DownloadUtils.dir()
                    + "  contains: " + DownloadUtils.describeDir());
            System.out.println("[export]   new files in your normal Downloads folder: "
                    + newFilesInDefaultDownloads(startedMillis));
            System.out.println("[export]   browser tabs open: " + driver.getWindowHandles().size()
                    + ", page: " + monitoring.getCurrentUrl());
            soft.fail(format + " download did not arrive within " + waitSeconds + "s");
            soft.assertAll();
            return;
        }
        System.out.printf("[export] %s: %s downloaded in %.1fs%n", format, file.getName(), seconds);
        showResult(format + " downloaded: " + file.getName());

        step("Check the " + format + " file contains " + Arrays.toString(expectedImeis));
        try {
            List<String> missing = FileContent.missingValues(FileContent.read(file), expectedImeis);
            soft.assertTrue(missing.isEmpty(), format + " file (" + file.getName()
                    + ") is missing assets shown in the list: " + missing);
        } catch (IOException e) {
            soft.fail(format + " file (" + file.getName() + ") could not be read: " + e.getMessage());
        }
        soft.assertAll();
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

    /** Names of the files that appeared in the user's normal Downloads folder since then (for the failure message). */
    private static String newFilesInDefaultDownloads(long sinceMillis) {
        File[] files = new File(System.getProperty("user.home"), "Downloads")
                .listFiles(f -> f.isFile() && f.lastModified() >= sinceMillis);
        if (files == null || files.length == 0) {
            return "(none)";
        }
        return Arrays.stream(files).map(File::getName).collect(Collectors.joining(", "));
    }

    // ------------------------------------------------------------------ TC_MON_201

    @Test(priority = 31, groups = {"monitoring", "filter", "regression"},
            description = "TC_MON_201 | Sub account filter: applies, is still selected on reopen, and its X removes it")
    public void subAccountFilter() {
        SoftAssert soft = new SoftAssert();

        step("Filter: Sub account = " + SUB_ACCOUNT);
        filter.openFilter().selectSubAccount(SUB_ACCOUNT).save();
        applied(soft, "Sub account = " + SUB_ACCOUNT, false);

        step("Reopen the filter panel - the sub-account should still be selected");
        filter.openFilter();
        soft.assertTrue(filter.isSubAccountSelected(SUB_ACCOUNT),
                "Sub account should still show '" + SUB_ACCOUNT + "' after reopening the filter");

        step("Remove the sub-account with its X");
        filter.clearSubAccount(SUB_ACCOUNT);
        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_202

    @DataProvider(name = "connectivity")
    public Object[][] connectivity() {
        return new Object[][]{{"Online"}, {"Offline"}};
    }

    @Test(priority = 32, groups = {"monitoring", "filter", "regression"}, dataProvider = "connectivity",
            description = "TC_MON_202 | Connectivity filter (Online / Offline) from a date applies and clears")
    public void connectivityFilter(String tab) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Connectivity = " + tab + ", from " + CONNECTIVITY_DAYS_AGO + " days ago");
        filter.openFilter();
        if ("Offline".equals(tab)) {
            filter.chooseConnectivity("Offline"); // Online is the default tab
        }
        filter.pickDateDaysAgo(AdvancedFilterPage.CONNECTIVITY, CONNECTIVITY_DAYS_AGO).save();
        applied(soft, "Connectivity " + tab + ", from " + CONNECTIVITY_DAYS_AGO + " days ago", false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_203

    @DataProvider(name = "comparisons")
    public Object[][] comparisons() {
        return new Object[][]{{"Less than"}, {"Greater than"}, {"Equal to"}};
    }

    @Test(priority = 33, groups = {"monitoring", "filter", "regression"}, dataProvider = "comparisons",
            description = "TC_MON_203 | Speed filter (Less than / Greater than / Equal to 5 km/h) applies and clears")
    public void speedFilter(String mode) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Speed " + mode + " 5");
        filter.openFilter().chooseSpeedMode(mode).typeSpeed("5").save();
        applied(soft, "Speed " + mode + " 5", false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_204

    @DataProvider(name = "motionStatuses")
    public Object[][] motionStatuses() {
        return new Object[][]{{"Stopped"}, {"Motion"}, {"Idle"}};
    }

    @Test(priority = 34, groups = {"monitoring", "filter", "regression"}, dataProvider = "motionStatuses",
            description = "TC_MON_204 | Motion status filter (Stopped / Motion / Idle) from a date applies and clears")
    public void motionStatusFilter(String status) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Motion status = " + status + ", from " + MOTION_DAYS_AGO + " days ago");
        filter.openFilter().chooseMotion(status)
                .pickDateDaysAgo(AdvancedFilterPage.MOTION, MOTION_DAYS_AGO).save();
        applied(soft, "Motion status " + status + ", from " + MOTION_DAYS_AGO + " days ago", false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_205

    @DataProvider(name = "lockStatuses")
    public Object[][] lockStatuses() {
        return new Object[][]{{"Locked"}, {"Unlocked"}, {"Partial"}};
    }

    @Test(priority = 35, groups = {"monitoring", "filter", "regression"}, dataProvider = "lockStatuses",
            description = "TC_MON_205 | Lock status filter (Locked / Unlocked / Partial) applies and clears")
    public void lockStatusFilter(String status) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Lock status = " + status);
        filter.openFilter()
                .chooseFromDropdown(AdvancedFilterPage.LOCK, "Select lock status", null, status).save();
        applied(soft, "Lock status " + status, false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_206

    @DataProvider(name = "gpsStatuses")
    public Object[][] gpsStatuses() {
        return new Object[][]{{"Fixed"}, {"Not Fixed"}};
    }

    @Test(priority = 36, groups = {"monitoring", "filter", "regression"}, dataProvider = "gpsStatuses",
            description = "TC_MON_206 | GPS status filter (Fixed / Not Fixed) applies and clears")
    public void gpsStatusFilter(String status) {
        SoftAssert soft = new SoftAssert();

        step("Filter: GPS status = " + status);
        filter.openFilter().chooseGps(status).save();
        applied(soft, "GPS " + status, false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_207

    @Test(priority = 37, groups = {"monitoring", "filter", "regression"},
            description = "TC_MON_207 | Vehicle type filter (JCB) applies and clears")
    public void vehicleTypeFilter() {
        SoftAssert soft = new SoftAssert();

        step("Filter: Vehicle type = JCB");
        filter.openFilter()
                .chooseFromDropdown(AdvancedFilterPage.VEHICLE_TYPE, null, "JCB", "JCB").save();
        applied(soft, "Vehicle type JCB", false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_208

    @DataProvider(name = "deviceTypes")
    public Object[][] deviceTypes() {
        return new Object[][]{{"Iot"}, {"Lock"}, {"Tracker"}};
    }

    @Test(priority = 38, groups = {"monitoring", "filter", "regression"}, dataProvider = "deviceTypes",
            description = "TC_MON_208 | Device type filter (Iot / Lock / Tracker) applies and clears")
    public void deviceTypeFilter(String type) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Device type = " + type);
        filter.openFilter()
                .chooseFromDropdown(AdvancedFilterPage.DEVICE_TYPE, "Select device type", null, type).save();
        applied(soft, "Device type " + type, false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_209

    @Test(priority = 39, groups = {"monitoring", "filter", "export", "regression"},
            description = "TC_MON_209 | Device model filter (TRAQLOC310P) applies, exports CSV / XLSX / PDF, and clears")
    public void deviceModelFilterAndExports() {
        SoftAssert soft = new SoftAssert();

        step("Filter: Device model = TRAQLOC310P (searching \"310\")");
        filter.openFilter()
                .chooseFromDropdown(AdvancedFilterPage.DEVICE_MODEL, "Select device model type", "310", "TRAQLOC310P")
                .save();
        applied(soft, "Device model TRAQLOC310P", true);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ TC_MON_210

    @Test(priority = 40, groups = {"monitoring", "filter", "regression"}, dataProvider = "comparisons",
            description = "TC_MON_210 | Battery level filter (Less than / Greater than / Equal to 50 %) applies and clears")
    public void batteryLevelFilter(String mode) {
        SoftAssert soft = new SoftAssert();

        step("Filter: Battery " + mode + " 50");
        filter.openFilter().chooseBatteryMode(mode).typeBattery("50").save();
        applied(soft, "Battery " + mode + " 50", false);

        clearAndVerify(soft);
        soft.assertAll();
    }

    // ------------------------------------------------------------------ shared checks

    /** After a filter is saved: check the total, then export (when this case or the config asks for it). */
    private void applied(SoftAssert soft, String description, boolean allFormats) {
        int total = monitoring.listTotal();
        System.out.println("[filter] " + description + " -> list total = " + (total < 0 ? "(none showing)" : total));

        if (total >= 0 && unfilteredTotal >= 0) {
            soft.assertTrue(total <= unfilteredTotal, description + ": filtered total " + total
                    + " is more than the unfiltered total " + unfilteredTotal);
        }

        boolean exportEach = Boolean.parseBoolean(ConfigReader.get("filter.export.each", "false"));
        if (!exportEach && !allFormats) {
            return;
        }
        boolean everyFormat = allFormats
                || Boolean.parseBoolean(ConfigReader.get("filter.export.all.formats", "false"));
        if (everyFormat) {
            for (String format : FORMATS) {
                exportAndCheck(soft, description, format);
            }
        } else {
            exportAndCheck(soft, description, FORMATS[rotatingFormat++ % FORMATS.length]);
        }
    }

    /** Clears every filter, applies the empty filter, and checks the list is back to every asset. */
    private void clearAndVerify(SoftAssert soft) {
        step("Clear the filter and check the list is back to " + unfilteredTotal + " assets");
        filter.clear();
        if (unfilteredTotal < 0) {
            return;
        }
        boolean back = PageWaits.until(driver, () -> monitoring.listTotal() == unfilteredTotal);
        soft.assertTrue(back, "List total after clearing the filter should be " + unfilteredTotal
                + " (unfiltered) but is " + monitoring.listTotal());
        showResult("List is back to " + monitoring.listTotal() + " assets");
    }

    // ------------------------------------------------------------------ export

    /** Downloads the current (filtered) list in this format and checks that a file arrives. */
    private void exportAndCheck(SoftAssert soft, String description, String format) {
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
            showResult(format + " downloaded: " + file.getName());
        }
    }
}