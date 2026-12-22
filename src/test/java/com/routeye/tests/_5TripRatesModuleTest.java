
package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.TripRatesRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddTripRatesPage;
import com.routeye.framework.pages.client.TripRatesListPage;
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
public class _5TripRatesModuleTest extends BaseTest {

    private static final String COL_ID = "TRIP RATE ID";
    private static final String COL_NAME = "TRIP RATE NAME";

    private TripRatesListPage tripRatesList;

    @BeforeClass(alwaysRun = true)
    public void openTripRatesPage() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
        new NavigationBar(driver).goToSettings();
        tripRatesList = new TripRatesListPage(driver).goTotripRatesTab();
        tripRatesList.waitForTableLoaded();
        tripRatesList.resetSearchIfNeeded();
    }

    // label shown in the report, header text(s) in the table ('|' separates alternative names)
    @DataProvider(name = "tripRatesColumns")
    public Object[][] tripRatesColumns() {
        return new Object[][]{
                {"Trip Rate ID", "TRIP RATE ID"},
                {"Trip Rate Name", "TRIP RATE NAME"},
                {"Rate Logic", "RATE LOGIC"},
                {"Rate (Unit Price)", "RATE (UNIT PRICE)"},
                {"Currency", "CURRENCY"},
                {"Tax Included", "TAX INCLUDED"},
                {"Tax Billing Type", "TAX BILLING TYPE"},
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
    public void createTripRateAndFindItBySearch() {
        AddTripRatesPage addTripRatesPage = tripRatesList.clickAdd();
   
        String modelName = ConfigReader.get("trip.rates.name") + "-" +
                String.valueOf(System.currentTimeMillis()).substring(11);
        
        addTripRatesPage.fillAndSubmit(new TripRatesRequest()
                .setTripRateName(modelName)
                .setRateLogic(ConfigReader.get("rate.logic"))
                .setRateUnitPrice(ConfigReader.get("rate.unit.price"))
                .setCurrencyType(ConfigReader.get("currency.type"))
                .setTaxIncluded(ConfigReader.get("tax.included"))
                .setTaxBillingType(ConfigReader.get("tax.billing.type")));


        //tripRatesList.waitUntilLoaded();          // back on the list = the save went through
        tripRatesList.waitForTableLoaded();

        tripRatesList.search(modelName);
        List<String> names = tripRatesList.getColumnValues(COL_NAME);
        Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new device: " + names);
        Assert.assertEquals(names.get(0), modelName, "Created device not found via search");

        tripRatesList.clearSearch();              // leave the full list showing for later tests
        tripRatesList.waitForTableToSettle();
    }

    // ---- 2. Searching ----

    @Test(priority = 2, dataProvider = "tripRatesColumns",
            description = "Searching a value taken from each column returns that device")
    public void searchByColumnValue(String label, String column) {
        tripRatesList.verifySearchByColumnValue(label, column);
    }

    @Test(priority = 3, description = "Search by part of a device name returns only matching rows")
    public void searchByPartialDeviceName() {
        tripRatesList.verifySearchByPartialName(COL_NAME);
    }

    @Test(priority = 4, description = "Search ignores letter case")
    public void searchIsCaseInsensitive() {
        tripRatesList.verifySearchIsCaseInsensitive(COL_NAME);
    }

    @Test(priority = 5, description = "Clearing the search box brings back the full list")
    public void clearingSearchRestoresFullList() {
        tripRatesList.verifyClearingSearchRestoresFullList(COL_NAME);
    }

    @Test(priority = 6, dataProvider = "noMatchSearchTerms",
            description = "Search with no match shows no rows and the page keeps working")
    public void searchWithNoMatchShowsNoRows(String term) {
        tripRatesList.verifySearchWithNoMatchShowsNoRows(term);
    }

    // ---- 3. Sorting ----

    @Test(priority = 7, dataProvider = "tripRatesColumns", description = "Column sorts ascending and descending")
    public void sortAscendingAndDescending(String label, String column) {
        tripRatesList.verifySortAscendingAndDescending(label, column);
    }

    // ---- 4. Filtering ----

    @Test(priority = 8, dataProvider = "tripRatesColumns", description = "Column filter keeps only matching rows")
    public void filterByColumn(String label, String column) {
        tripRatesList.verifyFilterByColumn(label, column);
    }

    @Test(priority = 9, dataProvider = "tripRatesColumns",
            description = "Every value in a column's filter list filters the table correctly")
    public void filterAllOptionsOfColumn(String label, String column) {
        tripRatesList.verifyFilterAllOptionsOfColumn(label, column);
    }

    @Test(priority = 10, dataProvider = "tripRatesColumns",
            description = "A value that does not exist shows no options in the filter list")
    public void filterWithNoMatchShowsNoOptions(String label, String column) {
        tripRatesList.verifyFilterWithNoMatchShowsNoOptions(label, column);
    }

    // ---- 5. Pagination ----

    @Test(priority = 11, description = "'Showing a-b of n' text agrees with the rows on screen")
    public void paginationSummaryMatchesRows() {
        tripRatesList.verifyPaginationSummaryMatchesRows();
    }

    @Test(priority = 12, description = "Page count and Next/Previous button states are consistent")
    public void paginationControlsReflectPageCount() {
        tripRatesList.verifyPaginationControlsReflectPageCount();
    }

    @Test(priority = 13, description = "Changing rows-per-page limits the rows shown")
    public void rowsPerPageLimitsTheTable() {
        tripRatesList.verifyRowsPerPageLimitsTheTable();
    }

    @Test(priority = 14, description = "Next / Previous move between pages and show different rows")
    public void nextAndPreviousPageNavigation() {
        tripRatesList.verifyNextAndPreviousPageNavigation();
    }

    // ---- 6. Export ----

    @Test(priority = 15, dataProvider = "exportFormats",
            description = "Verify CSV, PDF and Excel exports contain valid data and all expected columns")
    public void exportDownloadsValidFile(String format, String extension) throws Exception {
        ExportVerifier.verifyExport(format, extension,
                tripRatesList::exportAs,
                tripRatesList.getColumnValues(COL_ID),
                tripRatesList.getPaginationSummary()[2],
                tripRatesColumns());
    }
}
