package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.VehicleRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddVehiclePage;
import com.routeye.framework.pages.client.VehicleListPage;
import com.routeye.framework.utils.ExportVerifier;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;

/**
 * Settings -> vehicles. Every check below is a one-line call into BaseListPage; only the
 * priority, data and the vehicle-specific "create" test live here.
 */
public class _4VehicleModuleTest extends BaseTest {

    private static final String COL_ID = "vehicle ID";
    private static final String COL_NAME = "vehicle Brand Name";

    private VehicleListPage vehicleList;

    @BeforeClass(alwaysRun = true)
    public void openvehiclesPage() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
        new NavigationBar(driver).goToSettings();
        vehicleList = new VehicleListPage(driver).goVehicleTab();
        vehicleList.waitForTableLoaded();
        vehicleList.resetSearchIfNeeded();
    }

    // label shown in the report, header text(s) in the table ('|' separates alternative names)
    @DataProvider(name = "vehicleColumns")
    public Object[][] vehicleColumns() {
        return new Object[][]{
                {"Vehicle ID", "VEHICLE ID"},
                {"Client ID", "CLIENT ID"},
                {"Vehicle Brand Name", "VEHICLE BRAND NAME"},
                {"Vehicle Model Name", "VEHICLE MODEL NAME"},
                {"Vehicle Type", "VEHICLE TYPE"},
                {"Compaction Type", "COMPACTION TYPE"},
                {"Asset Type", "ASSET TYPE"},
                {"Status", "STATUS"}
        };
    }

    @DataProvider(name = "noMatchSearchTerms")
    public Object[][] noMatchSearchTerms() {
        return new Object[][]{{"NoSuchvehicle-ZZ-99999"}, {"!@#$%^&*()"}, {"' OR 1=1 --"}};
    }

    @DataProvider(name = "exportFormats")
    public Object[][] exportFormats() {
        return new Object[][]{{"CSV", ".csv"}, {"PDF", ".pdf"}, {"EXCEL", ".xlsx"}};
    }

    // ---- 1. Create (vehicle-specific) ----

    @Test(priority = 1, description = "Create a Vehicle model, then find it through the search box")
    public void createvehicleAndFindItBySearch() {
        AddVehiclePage addVehiclePage = vehicleList.clickAdd();

        // unique per run, so search finds exactly the vehicle this run created
        String modelName = ConfigReader.get("vehicle.brand.name")
                + (System.currentTimeMillis() % 1_000_000);
        String modelName2 = ConfigReader.get("vehicle.model.name")
                + (System.currentTimeMillis() % 1_000_000);

        addVehiclePage.fillAndSubmit(new VehicleRequest()
                .setVehicleBrandName(modelName)
                .setVehicleModelName(modelName2)
                .setCompactionType(ConfigReader.get("compaction.type"))
                .setAssetType(ConfigReader.get("asset.type"))
                .setVehicleType(ConfigReader.get("vehicle.type")));

        vehicleList.waitUntilLoaded();          // back on the list = the save went through
        vehicleList.waitForTableLoaded();

        vehicleList.search(modelName);
        List<String> names = vehicleList.getColumnValues(COL_NAME);
        Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new vehicle: " + names);
        Assert.assertEquals(names.get(0), modelName, "Created vehicle not found via search");

        vehicleList.clearSearch();              // leave the full list showing for later tests
        vehicleList.waitForTableToSettle();
    }

    // ---- 2. Searching ----

    @Test(priority = 2, dataProvider = "vehicleColumns",
            description = "Searching a value taken from each column returns that vehicle")
    public void searchByColumnValue(String label, String column) {
        vehicleList.verifySearchByColumnValue(label, column);
    }

    @Test(priority = 3, description = "Search by part of a vehicle name returns only matching rows")
    public void searchByPartialvehicleName() {
        vehicleList.verifySearchByPartialName(COL_NAME);
    }

    @Test(priority = 4, description = "Search ignores letter case")
    public void searchIsCaseInsensitive() {
        vehicleList.verifySearchIsCaseInsensitive(COL_NAME);
    }

    @Test(priority = 5, description = "Clearing the search box brings back the full list")
    public void clearingSearchRestoresFullList() {
        vehicleList.verifyClearingSearchRestoresFullList(COL_NAME);
    }

    @Test(priority = 6, dataProvider = "noMatchSearchTerms",
            description = "Search with no match shows no rows and the page keeps working")
    public void searchWithNoMatchShowsNoRows(String term) {
        vehicleList.verifySearchWithNoMatchShowsNoRows(term);
    }

    // ---- 3. Sorting ----

    @Test(priority = 7, dataProvider = "vehicleColumns", description = "Column sorts ascending and descending")
    public void sortAscendingAndDescending(String label, String column) {
        vehicleList.verifySortAscendingAndDescending(label, column);
    }

    // ---- 4. Filtering ----

    @Test(priority = 8, dataProvider = "vehicleColumns", description = "Column filter keeps only matching rows")
    public void filterByColumn(String label, String column) {
        vehicleList.verifyFilterByColumn(label, column);
    }

    @Test(priority = 9, dataProvider = "vehicleColumns",
            description = "Every value in a column's filter list filters the table correctly")
    public void filterAllOptionsOfColumn(String label, String column) {
        vehicleList.verifyFilterAllOptionsOfColumn(label, column);
    }

    @Test(priority = 10, dataProvider = "vehicleColumns",
            description = "A value that does not exist shows no options in the filter list")
    public void filterWithNoMatchShowsNoOptions(String label, String column) {
        vehicleList.verifyFilterWithNoMatchShowsNoOptions(label, column);
    }

    // ---- 5. Pagination ----

    @Test(priority = 11, description = "'Showing a-b of n' text agrees with the rows on screen")
    public void paginationSummaryMatchesRows() {
        vehicleList.verifyPaginationSummaryMatchesRows();
    }

    @Test(priority = 12, description = "Page count and Next/Previous button states are consistent")
    public void paginationControlsReflectPageCount() {
        vehicleList.verifyPaginationControlsReflectPageCount();
    }

    @Test(priority = 13, description = "Changing rows-per-page limits the rows shown")
    public void rowsPerPageLimitsTheTable() {
        vehicleList.verifyRowsPerPageLimitsTheTable();
    }

    @Test(priority = 14, description = "Next / Previous move between pages and show different rows")
    public void nextAndPreviousPageNavigation() {
        vehicleList.verifyNextAndPreviousPageNavigation();
    }

    // ---- 6. Export ----

    @Test(priority = 15, dataProvider = "exportFormats",
            description = "Verify CSV, PDF and Excel exports contain valid data and all expected columns")
    public void exportDownloadsValidFile(String format, String extension) throws Exception {
        ExportVerifier.verifyExport(format, extension,
                vehicleList::exportAs,
                vehicleList.getColumnValues(COL_ID),
                vehicleList.getPaginationSummary()[2],
                vehicleColumns());
    }
}

