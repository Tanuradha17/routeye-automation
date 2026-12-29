package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.VehicleRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddVehiclePage;
import com.routeye.framework.pages.client.VehicleListPage;
import com.routeye.framework.utils.ExportVerifier;
import com.routeye.framework.utils.UiPacer;

import org.testng.Assert;
import org.testng.SkipException;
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

    // ------------------------------------------------------------------
    // Shows the test case on the page: headline = which test + field, then what is being
    // processed, then the result (also written to the Console and the TestNG report).
    // Failures and skips are shown too, then re-thrown so TestNG still reports them.
    // ------------------------------------------------------------------
    private interface Check {
        void run() throws Exception;
    }

    private void step(String headline, String processing, String result, Check check) throws Exception {
        UiPacer.headline(driver, headline);
        UiPacer.note(driver, "Processing: " + processing);
        try {
            check.run();
        } catch (SkipException e) {
            UiPacer.result(driver, "SKIPPED: " + e.getMessage());
            throw e;
        } catch (AssertionError | RuntimeException e) {
            UiPacer.result(driver, "FAILED: " + shorten(e.getMessage()));
            throw e;
        }
        UiPacer.result(driver, "Result: " + result);
    }

    private static String shorten(String message) {
        if (message == null) {
            return "(no message)";
        }
        String oneLine = message.replaceAll("\\s+", " ").trim();
        return oneLine.length() > 140 ? oneLine.substring(0, 137) + "..." : oneLine;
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

    @Test(priority = 1,
            description = "Create: fill the Add Vehicle form, save, then search the list for the new vehicle")
    public void createvehicleAndFindItBySearch() throws Exception {
        // unique per run, so search finds exactly the vehicle this run created
        String brandName = ConfigReader.get("vehicle.brand.name")
                + (System.currentTimeMillis() % 1_000_000);
        String modelName = ConfigReader.get("vehicle.model.name")
                + (System.currentTimeMillis() % 1_000_000);

        step("TC-1 Create vehicle | " + brandName,
                "filling the Add Vehicle form (brand, model, compaction type, asset type, vehicle type), "
                        + "saving, then searching for it",
                "vehicle " + brandName + " is saved and found in the list (1 match)",
                () -> {
                    AddVehiclePage addVehiclePage = vehicleList.clickAdd();
                    addVehiclePage.fillAndSubmit(new VehicleRequest()
                            .setVehicleBrandName(brandName)
                            .setVehicleModelName(modelName)
                            .setCompactionType(ConfigReader.get("compaction.type"))
                            .setAssetType(ConfigReader.get("asset.type"))
                            .setVehicleType(ConfigReader.get("vehicle.type")));

                    vehicleList.waitUntilLoaded();          // back on the list = the save went through
                    vehicleList.waitForTableLoaded();

                    UiPacer.note(driver, "Searching the list for " + brandName);
                    vehicleList.search(brandName);

                    List<String> names = vehicleList.getColumnValues(COL_NAME);
                    Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new vehicle: " + names);
                    Assert.assertEquals(names.get(0), brandName, "Created vehicle not found via search");

                    vehicleList.clearSearch();              // leave the full list showing for later tests
                    vehicleList.waitForTableToSettle();
                });
    }

    // ---- 2. Searching ----

    @Test(priority = 2, dataProvider = "vehicleColumns",
            description = "Search: a value taken from each column returns that vehicle (field = each list column)")
    public void searchByColumnValue(String label, String column) throws Exception {
        step("TC-2 Search | Field: " + label,
                "take a value from the " + label + " column, search it, check every row and the 'Showing' count",
                "searching " + label + " returns only the matching rows",
                () -> vehicleList.verifySearchByColumnValue(label, column));
    }

    @Test(priority = 3, description = "Search: part of a vehicle name returns only matching rows")
    public void searchByPartialvehicleName() throws Exception {
        step("TC-3 Search | Field: Vehicle Brand Name (partial text)",
                "search with the first half of a vehicle brand name",
                "only rows containing that text are shown",
                () -> vehicleList.verifySearchByPartialName(COL_NAME));
    }

    @Test(priority = 4, description = "Search: letter case is ignored")
    public void searchIsCaseInsensitive() throws Exception {
        step("TC-4 Search | Field: Vehicle Brand Name (UPPER CASE)",
                "search a vehicle brand name in capital letters",
                "the vehicle is still found",
                () -> vehicleList.verifySearchIsCaseInsensitive(COL_NAME));
    }

    @Test(priority = 5, description = "Search: clearing the search box brings back the full list")
    public void clearingSearchRestoresFullList() throws Exception {
        step("TC-5 Search | Field: Vehicle Brand Name (clear)",
                "search a vehicle, then clear the search box",
                "the full list is back",
                () -> vehicleList.verifyClearingSearchRestoresFullList(COL_NAME));
    }

    @Test(priority = 6, dataProvider = "noMatchSearchTerms",
            description = "Search (negative): a term that matches nothing shows no rows and the page keeps working")
    public void searchWithNoMatchShowsNoRows(String term) throws Exception {
        step("TC-6 Search (negative) | Term: " + term,
                "search a term that does not exist",
                "no rows are shown and the list recovers after clearing",
                () -> vehicleList.verifySearchWithNoMatchShowsNoRows(term));
    }

    // ---- 3. Sorting ----

    @Test(priority = 7, dataProvider = "vehicleColumns",
            description = "Sort: each column sorts ascending and descending")
    public void sortAscendingAndDescending(String label, String column) throws Exception {
        step("TC-7 Sort | Field: " + label,
                "click the sort icon of " + label + " until the list is ascending, then descending",
                label + " sorts both ways",
                () -> vehicleList.verifySortAscendingAndDescending(label, column));
    }

    // ---- 4. Filtering ----

    @Test(priority = 8, dataProvider = "vehicleColumns",
            description = "Filter: choosing a value in a column's filter keeps only matching rows")
    public void filterByColumn(String label, String column) throws Exception {
        step("TC-8 Filter | Field: " + label,
                "open the " + label + " filter, pick one value, apply, check the rows",
                "only rows with that " + label + " are shown",
                () -> vehicleList.verifyFilterByColumn(label, column));
    }

//    @Test(priority = 9, dataProvider = "vehicleColumns",
//            description = "Filter: every value in a column's filter list filters the table correctly")
//    public void filterAllOptionsOfColumn(String label, String column) throws Exception {
//        step("TC-9 Filter (all values) | Field: " + label,
//                "apply each value of the " + label + " filter one by one and compare rows and counts",
//                "every " + label + " value filters correctly",
//                () -> vehicleList.verifyFilterAllOptionsOfColumn(label, column));
//    }

    @Test(priority = 10, dataProvider = "vehicleColumns",
            description = "Filter (negative): a value that does not exist shows no options")
    public void filterWithNoMatchShowsNoOptions(String label, String column) throws Exception {
        step("TC-10 Filter (negative) | Field: " + label,
                "type a value that does not exist in the " + label + " filter",
                "the filter list is empty and the table is unchanged",
                () -> vehicleList.verifyFilterWithNoMatchShowsNoOptions(label, column));
    }

    // ---- 5. Pagination ----

    @Test(priority = 11, description = "Pagination: 'Showing a-b of n' text agrees with the rows on screen")
    public void paginationSummaryMatchesRows() throws Exception {
        step("TC-11 Pagination | Field: Showing text",
                "compare the 'Showing a-b of n' text with the rows on screen",
                "the text and the rows agree",
                () -> vehicleList.verifyPaginationSummaryMatchesRows());
    }

    @Test(priority = 12, description = "Pagination: page count and Next/Previous button states are consistent")
    public void paginationControlsReflectPageCount() throws Exception {
        step("TC-12 Pagination | Field: page count and buttons",
                "check the 'of N' page count and whether Next / Previous are enabled",
                "page count and buttons match the number of records",
                () -> vehicleList.verifyPaginationControlsReflectPageCount());
    }

    @Test(priority = 13, description = "Pagination: rows-per-page (10, 25, 50, 100, All) limits the rows shown")
    public void rowsPerPageLimitsTheTable() throws Exception {
        step("TC-13 Pagination | Field: Rows per page",
                "choose each rows-per-page option and count the rows",
                "each option shows the right number of rows",
                () -> vehicleList.verifyRowsPerPageLimitsTheTable());
    }

    @Test(priority = 14, description = "Pagination: Next / Previous move between pages and show different rows")
    public void nextAndPreviousPageNavigation() throws Exception {
        step("TC-14 Pagination | Field: Next / Previous",
                "click Next to the last page, then Previous back to page 1",
                "every page shows the right rows and Previous returns through all pages to page 1",
                () -> vehicleList.verifyNextAndPreviousPageNavigation());
    }

    // ---- 6. Export ----

    @Test(priority = 15, dataProvider = "exportFormats",
            description = "Export: CSV, PDF and Excel files contain valid data and all expected columns")
    public void exportDownloadsValidFile(String format, String extension) throws Exception {
        step("TC-15 Export | Format: " + format,
                "export the list as " + format + ", wait for the " + extension + " file, check its columns and records",
                format + " file downloaded and matches the list",
                () -> ExportVerifier.verifyExport(format, extension,
                        vehicleList::exportAs,
                        vehicleList.getColumnValues(COL_ID),
                        vehicleList.getPaginationSummary()[2],
                        vehicleColumns()));
    }
}

