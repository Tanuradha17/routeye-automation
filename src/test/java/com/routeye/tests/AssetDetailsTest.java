package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.monitoring.CommandPage;
import com.routeye.framework.pages.monitoring.MonitoringPage;
import com.routeye.framework.pages.monitoring.TrackplayPage;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.util.List;

/**
 * Monitoring -> select an asset -> the Asset Details panel and its buttons
 * (Trackplay, Live Tracking, Send Command).
 *
 * The details, Trackplay and Live Tracking tests use the first asset in the list.
 * The Send Command tests always use one chosen device (IMEI 789088893708 unless
 * monitoring.test.imei says otherwise) and search for it first.
 *
 * Each @Test logs in and runs on its own, so one broken flow doesn't stop
 * the others. Only sendUnlockThenLockCommand sends commands to the device: the other command tests
 * only open the page, select an option, and generate a passcode (with the right and a wrong password).
 */
public class AssetDetailsTest extends BaseTest {

    /** Logs in and opens Monitoring. */
    private MonitoringPage openMonitoring() {
        ensureLoggedIn();
        // No page reload between tests when only the search text / chip need resetting
        return new MonitoringPage(driver).openWithoutReloading();
    }

    /** The first asset in the list. */
    private String firstAssetImei(MonitoringPage monitoring) {
        List<String> imeis = monitoring.cardImeis();
        Assert.assertFalse(imeis.isEmpty(), "Monitoring should list at least one asset");
        return imeis.get(0);
    }

    @Test(description = "Selecting an asset highlights it and opens the Asset Details panel")
    public void selectingAnAssetShowsItsDetails() {
        MonitoringPage monitoring = openMonitoring();
        String imei = firstAssetImei(monitoring);
        monitoring.selectAsset(imei);

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(monitoring.isAssetCardSelected(imei), "The card for " + imei + " should be highlighted");
        soft.assertTrue(monitoring.isTextShown("Asset Status"), "Asset Info tab should show Asset Status");
        soft.assertTrue(monitoring.isTextShown("Location Info"), "Asset Info tab should show Location Info");

        // Asset Alerts replaces the info sections, Asset Info brings them back
        monitoring.openAssetAlertsTab();
        soft.assertTrue(monitoring.isTextHidden("Asset Status"), "Asset Alerts tab should hide Asset Status");
        monitoring.openAssetInfoTab();
        soft.assertTrue(monitoring.isTextShown("Asset Status"), "Asset Info tab should show Asset Status again");

        soft.assertAll();
    }

    @Test(description = "Trackplay opens for the selected asset, and Back returns to Monitoring")
    public void trackplayRedirectAndBack() {
        MonitoringPage monitoring = openMonitoring();
        String imei = firstAssetImei(monitoring);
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
            pause(6000);
        } catch (RuntimeException e) {
            soft.fail("Could not click Load Track: " + e.getMessage());
        }

        trackplay.clickBack();
        soft.assertTrue(monitoring.isOpen(), "Back should return to Monitoring: " + monitoring.getCurrentUrl());

        soft.assertAll();
    }

    @Test(description = "Live Tracking leaves Monitoring for the live tracking module")
    public void liveTrackingRedirect() {
        MonitoringPage monitoring = openMonitoring();
        String imei = firstAssetImei(monitoring);
        monitoring.selectAsset(imei);

        monitoring.openLiveTracking();

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(monitoring.hasLeftMonitoring(), "Live Tracking should leave the Monitoring page");
        System.out.println("[live tracking] opened: " + monitoring.getCurrentUrl());
        pause(5000); // stay on Live Tracking for a few seconds before going back

        monitoring.goBack();
        soft.assertTrue(monitoring.isOpen(), "Browser Back should return to Monitoring");

        soft.assertAll();
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Password of the user the tests log in as. The passcode form asks for exactly this password. */
    private static String loginPassword() {
        return ConfigReader.get("test.password");
    }

    /** The device the Send Command tests use. Override with monitoring.test.imei in config.properties. */
    private static String commandTestImei() {
        return ConfigReader.get("monitoring.test.imei", "789088893708");
    }

    /** Opens Monitoring, searches for the command test device, selects it and opens its command page. */
    private CommandPage openCommandPage() {
        MonitoringPage monitoring = openMonitoring();
        String imei = commandTestImei();
        monitoring.search(imei);
        Assert.assertTrue(monitoring.waitUntilCardsContain(imei),
                "Asset " + imei + " should be in the Monitoring list for this login and environment");
        monitoring.selectAsset(imei);
        return monitoring.openSendCommand();
    }

    @Test(description = "Send Command opens the command page with its options (nothing is sent)")
    public void sendCommandPageOpens() {
        CommandPage command = openCommandPage();

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(command.isOpen(), "The command page should open with the command dropdown");
        soft.assertEquals(command.commandOptions(), List.of("Select a command", "Lock", "Unlock", "Restart"),
                "Command dropdown options");
        soft.assertFalse(command.isSendCommandEnabled(), "Send Command should be disabled until a command is chosen");

        command.selectCommand("Unlock"); // choosing an option sends nothing
        soft.assertTrue(command.waitUntilSendCommandEnabled(), "Send Command should enable once a command is chosen");

        soft.assertAll();
    }

    @Test(description = "Send Command: sends Unlock, then Lock, to the command test device (REAL commands)")
    public void sendUnlockThenLockCommand() {
        CommandPage command = openCommandPage();
        SoftAssert soft = new SoftAssert();

        for (String name : new String[]{"Unlock", "Lock"}) {
            if (!command.isOpen()) {
                // the page moved on after the previous send - open the command page again
                command = openCommandPage();
            }
            List<String> appeared = new java.util.ArrayList<>();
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
                boolean queued = appeared.stream().anyMatch(line -> line.toLowerCase().contains("already queued"));
                if (!queued) {
                    break;
                }
                if (attempt == 6) {
                    soft.fail(name + " could not be sent: a previous command stayed queued for 60 seconds: " + appeared);
                } else {
                    pause(10000);
                }
            }
            soft.assertFalse(appeared.stream().anyMatch(line -> {
                        String text = line.toLowerCase();
                        return text.contains("fail") || text.contains("error");
                    }),
                    name + " command was rejected: " + appeared);

            pause(5000); // give the device / page a moment before the next command
        }

        soft.assertAll();
    }

    @Test(description = "Generate Passcode with the logged-in user's password is accepted (Send Command is never clicked)")
    public void passcodeIsGeneratedWithCorrectPassword() {
        CommandPage command = openCommandPage();
        command.selectCommand("Unlock");

        List<String> appeared = command.generatePasscode(loginPassword());
        System.out.println("[passcode] text that appeared after Generate: " + appeared);

        SoftAssert soft = new SoftAssert();
        soft.assertFalse(appeared.isEmpty(), "Something should appear after Generate (the passcode)");
        soft.assertFalse(appeared.stream().anyMatch(line -> line.toLowerCase().contains("incorrect password")),
                "The logged-in user's password should not be rejected: " + appeared);

        soft.assertAll();
    }

    @Test(description = "Generate Passcode with a wrong password shows the incorrect-password message")
    public void wrongPasswordIsRejected() {
        CommandPage command = openCommandPage();
        command.selectCommand("Unlock");

        command.requestPasscode("wrong-password-" + System.currentTimeMillis());

        SoftAssert soft = new SoftAssert();
        soft.assertTrue(command.isIncorrectPasswordMessageShown(),
                "A wrong password should show \"Incorrect password. Please try again\"");
        soft.assertAll();
    }
}