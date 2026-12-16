//package com.routeye.tests;
//
//import com.routeye.framework.config.ConfigReader;
//import com.routeye.framework.pages.LoginPage;
//import com.routeye.framework.pages.monitoring.MonitoringPage;
//import com.routeye.framework.utils.DownloadUtils;
//import com.routeye.framework.utils.FileContent;
//import org.testng.Assert;
//import org.testng.annotations.Test;
//import org.testng.asserts.SoftAssert;
//
//import java.io.File;
//import java.io.IOException;
//import java.util.Arrays;
//import java.util.List;
//import java.util.Set;
//import java.util.stream.Collectors;
//
///**
// * Monitoring -> Download (CSV, XLSX, PDF), one after another, with the list filtered
// * to the test asset. Each file must arrive and contain that asset's IMEI.
// *
// * Needs DownloadUtils (with snapshot()/waitForFile(...,Set,...)), FileContent
// * and the PDFBox dependency from the Devices export work, and the download
// * settings in DriverFactory.
// */
//public class MonitoringExportTest extends BaseTest {
//
//    @Test(description = "Monitoring: CSV, XLSX and PDF downloads arrive and contain the listed assets")
//    public void exportsContainTheListedAssets() {
//        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
//                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
//
//        MonitoringPage monitoring = new MonitoringPage(driver).open();
//
//        // Filter the list to the test asset, so the files must contain it
//        String imei = ConfigReader.get("monitoring.test.imei", "789088893708");
//        monitoring.search(imei);
//        Assert.assertTrue(monitoring.waitUntilCardsContain(imei),
//                "Asset " + imei + " should be in the Monitoring list for this login and environment");
//        String[] expectedImeis = {imei};
//
//        SoftAssert soft = new SoftAssert();
//        verifyExport(soft, monitoring, "CSV", ".csv", expectedImeis);
//        verifyExport(soft, monitoring, "XLSX", ".xlsx", expectedImeis);
//        verifyExport(soft, monitoring, "PDF", ".pdf", expectedImeis);
//        soft.assertAll();
//    }
//
//    private void verifyExport(SoftAssert soft, MonitoringPage monitoring, String format,
//                              String extension, String... expectedValues) {
//        int waitSeconds = Integer.parseInt(ConfigReader.get("download.wait.seconds", "30"));
//
//        DownloadUtils.clean();
//        Set<String> alreadyThere = DownloadUtils.snapshot();
//        long startedMillis = System.currentTimeMillis();
//        long started = System.nanoTime();
//        monitoring.export(format);
//        File file = DownloadUtils.waitForFile(waitSeconds, alreadyThere, extension);
//        double seconds = (System.nanoTime() - started) / 1_000_000_000.0;
//
//        if (file == null) {
//            System.out.printf("[export] %s: NO FILE after %.1fs.%n", format, seconds);
//            System.out.println("[export]   test download folder : " + DownloadUtils.dir()
//                    + "  contains: " + DownloadUtils.describeDir());
//            System.out.println("[export]   new files in your normal Downloads folder: "
//                    + newFilesInDefaultDownloads(startedMillis));
//            System.out.println("[export]   browser tabs open: " + driver.getWindowHandles().size()
//                    + ", page: " + monitoring.getCurrentUrl());
//            soft.fail(format + " download did not arrive within " + waitSeconds + "s");
//            return;
//        }
//        System.out.printf("[export] %s: %s downloaded in %.1fs%n", format, file.getName(), seconds);
//
//        try {
//            List<String> missing = FileContent.missingValues(FileContent.read(file), expectedValues);
//            soft.assertTrue(missing.isEmpty(), format + " file (" + file.getName()
//                    + ") is missing assets shown in the list: " + missing);
//        } catch (IOException e) {
//            soft.fail(format + " file (" + file.getName() + ") could not be read: " + e.getMessage());
//        }
//    }
//
//    /** Files that appeared in the user's normal Downloads folder since the export was clicked. */
//    private static String newFilesInDefaultDownloads(long sinceMillis) {
//        File[] files = new File(System.getProperty("user.home"), "Downloads")
//                .listFiles(f -> f.isFile() && f.lastModified() >= sinceMillis);
//        if (files == null || files.length == 0) {
//            return "(none)";
//        }
//        return Arrays.stream(files).map(File::getName).collect(Collectors.joining(", "));
//    }
//}


package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.monitoring.MonitoringPage;
import com.routeye.framework.utils.DownloadUtils;
import com.routeye.framework.utils.FileContent;
import com.routeye.framework.utils.PageWaits;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Monitoring -> Download (CSV, XLSX, PDF), one after another. Each file must
 * arrive and contain the IMEIs of the first assets the list is showing.
 *
 * Needs DownloadUtils (with snapshot()/waitForFile(...,Set,...)), FileContent
 * and the PDFBox dependency from the Devices export work, and the download
 * settings in DriverFactory.
 */
public class MonitoringExportTest extends BaseTest {

    @Test(description = "Monitoring: CSV, XLSX and PDF downloads arrive and contain the listed assets")
    public void exportsContainTheListedAssets() {
        ensureLoggedIn();

        MonitoringPage monitoring = new MonitoringPage(driver).open();

        // The files should contain the assets the list is showing
        List<String> listed = monitoring.cardImeis();
        Assert.assertFalse(listed.isEmpty(), "Monitoring should list at least one asset");
        String[] expectedImeis = listed.subList(0, Math.min(3, listed.size())).toArray(new String[0]);

        SoftAssert soft = new SoftAssert();
        verifyExport(soft, monitoring, "CSV", ".csv", expectedImeis);
        verifyExport(soft, monitoring, "XLSX", ".xlsx", expectedImeis);
        verifyExport(soft, monitoring, "PDF", ".pdf", expectedImeis);
        soft.assertAll();
    }

    private void verifyExport(SoftAssert soft, MonitoringPage monitoring, String format,
                              String extension, String... expectedValues) {
        int waitSeconds = Integer.parseInt(ConfigReader.get("download.wait.seconds", "30"));

        DownloadUtils.clean();
        Set<String> alreadyThere = DownloadUtils.snapshot();
        long startedMillis = System.currentTimeMillis();
        long started = System.nanoTime();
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
            return;
        }
        System.out.printf("[export] %s: %s downloaded in %.1fs%n", format, file.getName(), seconds);

        try {
            List<String> missing = FileContent.missingValues(FileContent.read(file), expectedValues);
            soft.assertTrue(missing.isEmpty(), format + " file (" + file.getName()
                    + ") is missing assets shown in the list: " + missing);
        } catch (IOException e) {
            soft.fail(format + " file (" + file.getName() + ") could not be read: " + e.getMessage());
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

    /** Names of the files that appeared in the user's normal Downloads folder since then (for the failure message). */
    private static String newFilesInDefaultDownloads(long sinceMillis) {
        File[] files = new File(System.getProperty("user.home"), "Downloads")
                .listFiles(f -> f.isFile() && f.lastModified() >= sinceMillis);
        if (files == null || files.length == 0) {
            return "(none)";
        }
        return Arrays.stream(files).map(File::getName).collect(Collectors.joining(", "));
    }
}
