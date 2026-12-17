package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.SettingRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddSettingPage;
import com.routeye.framework.pages.client.SettingListPage;
import com.routeye.framework.pages.client.SettingListPage.ExportFormat;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.FileContent;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * Settings -> Devices. Creates a device model, then, in this order:
 *   1. exports the full list as PDF, Excel and CSV (one after another) and
 *      checks each file contains the new device's data and an existing device's data,
 *   2. searches for the new device and checks the list shows the data entered,
 *   3. searches for a device that already exists, and checks the new one is hidden.
 *
 * Uses SoftAssert so one failing check doesn't hide the others - every
 * check runs and all failures are reported together at the end.
 */
public class _3SettingModuleTest extends BaseTest {

    @Test(description = "Create a device model, then verify the exports first, then search on the list")
    public void createDeviceAndVerifyExportAndSearch() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));

        new NavigationBar(driver).goToSettings();
        SettingListPage deviceList = new SettingListPage(driver).goToDevicesTab();
        AddSettingPage addDevicePage = deviceList.clickAdd();

        // Unique per run, so search can find exactly the device this run created
        String modelName = ConfigReader.get("device.model.prefix")
                + (System.currentTimeMillis() % 1_000_000);

        SettingRequest request = new SettingRequest()
                .setDeviceModelName(modelName)
                .setManufacturerName(ConfigReader.get("device.manufacturer"))
                .setDeviceType(ConfigReader.get("device.type"))
                .setIpAddress(ConfigReader.get("device.ip"))
                .setPort(ConfigReader.get("device.port"));

        addDevicePage.fillAndSubmit(request);

        // Back on the list = the save went through
        deviceList.waitUntilLoaded();

        SoftAssert soft = new SoftAssert();

        String existingModel = ConfigReader.get("device.existing.model");
        String existingManufacturer = ConfigReader.get("device.existing.manufacturer");
        String existingIp = ConfigReader.get("device.existing.ip");

        // 1. Export the full list in every format, one at a time, and check each file
        String[] expectedInFiles = {
                modelName, request.getManufacturerName(), request.getIpAddress(), request.getPort(),
                existingModel, existingIp};
        for (ExportFormat format : ExportFormat.values()) {
            verifyExport(soft, deviceList, format, expectedInFiles);
        }

        // 2. Search for the new device: the list shows the data we entered
        deviceList.search(modelName);
        soft.assertTrue(deviceList.isCellShown(modelName),
                "List should show the new model name: " + modelName);
        soft.assertTrue(deviceList.isCellShown(request.getManufacturerName()),
                "List should show the new manufacturer: " + request.getManufacturerName());
        soft.assertTrue(deviceList.isCellShown(request.getIpAddress()),
                "List should show the new IP address: " + request.getIpAddress());

        // 3. Search for a device that already exists: it shows, and the new one is hidden
        deviceList.search(existingModel);
        soft.assertTrue(deviceList.isCellShown(existingModel),
                "Searching should show the existing model name: " + existingModel);
        soft.assertTrue(deviceList.isCellShown(existingManufacturer),
                "Searching should show the existing device's manufacturer: " + existingManufacturer);
        soft.assertTrue(deviceList.isCellShown(existingIp),
                "Searching should show the existing device's IP address: " + existingIp);
        soft.assertTrue(deviceList.isDeviceNotListed(modelName),
                "Searching for " + existingModel + " should hide the new device: " + modelName);

        soft.assertAll();
    }

    /**
     * Exports in the given format, waits for the NEW file, and checks every
     * expected value is inside it. Prints how long the export took, and what
     * was in the download folder if nothing arrived.
     */
    private void verifyExport(SoftAssert soft, SettingListPage deviceList,
                              ExportFormat format, String... expectedValues) {
        int waitSeconds = Integer.parseInt(ConfigReader.get("download.wait.seconds", "30"));

        DownloadUtils.clean();
        Set<String> alreadyThere = DownloadUtils.snapshot(); // anything that couldn't be deleted
        long started = System.nanoTime();
        deviceList.exportAs(format);
        File file = DownloadUtils.waitForFile(waitSeconds, alreadyThere, format.extensions());
        double seconds = (System.nanoTime() - started) / 1_000_000_000.0;

        if (file == null) {
            System.out.printf("[export] %s: NO FILE after %.1fs. Download folder: %s. Browser tabs open: %d%n",
                    format, seconds, DownloadUtils.describeDir(), driver.getWindowHandles().size());
            soft.fail(format + " export did not download a file within " + waitSeconds + "s");
            return;
        }
        System.out.printf("[export] %s: %s downloaded in %.1fs%n", format, file.getName(), seconds);

        try {
            List<String> missing = FileContent.missingValues(FileContent.read(file), expectedValues);
            soft.assertTrue(missing.isEmpty(), format + " export (" + file.getName()
                    + ") is missing data shown on the list page: " + missing);
        } catch (IOException e) {
            soft.fail(format + " export (" + file.getName() + ") could not be read: " + e.getMessage());
        }
    }
}
