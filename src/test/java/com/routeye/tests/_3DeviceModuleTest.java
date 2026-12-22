package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.DeviceRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddDevicePage;
import com.routeye.framework.pages.client.DeviceListPage;
import com.routeye.framework.utils.ExportVerifier;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;

/**
 * Settings -> Devices. Every check below is a one-line call into BaseListPage; only the
 * priority, data and the device-specific "create" test live here.
 */
public class _3DeviceModuleTest extends BaseTest {

    private static final String COL_ID = "DEVICE MODEL ID";
    private static final String COL_NAME = "DEVICE MODEL NAME";

    private DeviceListPage deviceList;

    @BeforeClass(alwaysRun = true)
    public void openDevicesPage() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
        new NavigationBar(driver).goToSettings();
        deviceList = new DeviceListPage(driver).goToDevicesTab();
        deviceList.waitForTableLoaded();
        deviceList.resetSearchIfNeeded();
    }

    // label shown in the report, header text(s) in the table ('|' separates alternative names)
    @DataProvider(name = "deviceColumns")
    public Object[][] deviceColumns() {
        return new Object[][]{
                {"Device Model Id", "DEVICE MODEL ID"},
                {"Client ID", "CLIENT ID"},
                {"Device Model Name", "DEVICE MODEL NAME"},
                {"Device Manufacturer Name", "DEVICE MANUFACTURER NAME|DEVICE MANUFACTURER"},
                {"Device Type", "DEVICE TYPE"},
                {"IP Address", "IP ADDRESS|IP"},
                {"Port", "PORT"},
                {"Status", "STATUS"}
        };
    }

    @DataProvider(name = "noMatchSearchTerms")
    public Object[][] noMatchSearchTerms() {
        return new Object[][]{{"NoSuchDevice-ZZ-99999"}, {"!@#$%^&*()"}, {"' OR 1=1 --"}};
    }

    @DataProvider(name = "exportFormats")
    public Object[][] exportFormats() {
        return new Object[][]{{"CSV", ".csv"}, {"PDF", ".pdf"}, {"EXCEL", ".xlsx"}};
    }

    // ---- 1. Create (device-specific) ----

    @Test(priority = 1, description = "Create a device model, then find it through the search box")
    public void createDeviceAndFindItBySearch() {
        AddDevicePage addDevicePage = deviceList.clickAdd();

        // unique per run, so search finds exactly the device this run created
        String modelName = ConfigReader.get("device.model.prefix")
                + (System.currentTimeMillis() % 1_000_000);

        addDevicePage.fillAndSubmit(new DeviceRequest()
                .setDeviceModelName(modelName)
                .setManufacturerName(ConfigReader.get("device.manufacturer"))
                .setDeviceType(ConfigReader.get("device.type"))
                .setIpAddress(ConfigReader.get("device.ip"))
                .setPort(ConfigReader.get("device.port")));

        deviceList.waitUntilLoaded();          // back on the list = the save went through
        deviceList.waitForTableLoaded();

        deviceList.search(modelName);
        List<String> names = deviceList.getColumnValues(COL_NAME);
        Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new device: " + names);
        Assert.assertEquals(names.get(0), modelName, "Created device not found via search");

        deviceList.clearSearch();              // leave the full list showing for later tests
        deviceList.waitForTableToSettle();
    }

    // ---- 2. Searching ----

    @Test(priority = 2, dataProvider = "deviceColumns",
            description = "Searching a value taken from each column returns that device")
    public void searchByColumnValue(String label, String column) {
        deviceList.verifySearchByColumnValue(label, column);
    }

    @Test(priority = 3, description = "Search by part of a device name returns only matching rows")
    public void searchByPartialDeviceName() {
        deviceList.verifySearchByPartialName(COL_NAME);
    }

    @Test(priority = 4, description = "Search ignores letter case")
    public void searchIsCaseInsensitive() {
        deviceList.verifySearchIsCaseInsensitive(COL_NAME);
    }

    @Test(priority = 5, description = "Clearing the search box brings back the full list")
    public void clearingSearchRestoresFullList() {
        deviceList.verifyClearingSearchRestoresFullList(COL_NAME);
    }

    @Test(priority = 6, dataProvider = "noMatchSearchTerms",
            description = "Search with no match shows no rows and the page keeps working")
    public void searchWithNoMatchShowsNoRows(String term) {
        deviceList.verifySearchWithNoMatchShowsNoRows(term);
    }

    // ---- 3. Sorting ----

    @Test(priority = 7, dataProvider = "deviceColumns", description = "Column sorts ascending and descending")
    public void sortAscendingAndDescending(String label, String column) {
        deviceList.verifySortAscendingAndDescending(label, column);
    }

    // ---- 4. Filtering ----

    @Test(priority = 8, dataProvider = "deviceColumns", description = "Column filter keeps only matching rows")
    public void filterByColumn(String label, String column) {
        deviceList.verifyFilterByColumn(label, column);
    }

    @Test(priority = 9, dataProvider = "deviceColumns",
            description = "Every value in a column's filter list filters the table correctly")
    public void filterAllOptionsOfColumn(String label, String column) {
        deviceList.verifyFilterAllOptionsOfColumn(label, column);
    }

    @Test(priority = 10, dataProvider = "deviceColumns",
            description = "A value that does not exist shows no options in the filter list")
    public void filterWithNoMatchShowsNoOptions(String label, String column) {
        deviceList.verifyFilterWithNoMatchShowsNoOptions(label, column);
    }

    // ---- 5. Pagination ----

    @Test(priority = 11, description = "'Showing a-b of n' text agrees with the rows on screen")
    public void paginationSummaryMatchesRows() {
        deviceList.verifyPaginationSummaryMatchesRows();
    }

    @Test(priority = 12, description = "Page count and Next/Previous button states are consistent")
    public void paginationControlsReflectPageCount() {
        deviceList.verifyPaginationControlsReflectPageCount();
    }

    @Test(priority = 13, description = "Changing rows-per-page limits the rows shown")
    public void rowsPerPageLimitsTheTable() {
        deviceList.verifyRowsPerPageLimitsTheTable();
    }

    @Test(priority = 14, description = "Next / Previous move between pages and show different rows")
    public void nextAndPreviousPageNavigation() {
        deviceList.verifyNextAndPreviousPageNavigation();
    }

    // ---- 6. Export ----

    @Test(priority = 15, dataProvider = "exportFormats",
            description = "Verify CSV, PDF and Excel exports contain valid data and all expected columns")
    public void exportDownloadsValidFile(String format, String extension) throws Exception {
        ExportVerifier.verifyExport(format, extension,
                deviceList::exportAs,
                deviceList.getColumnValues(COL_ID),
                deviceList.getPaginationSummary()[2],
                deviceColumns());
    }
}
