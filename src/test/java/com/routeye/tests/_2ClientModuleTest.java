//package com.routeye.tests;
//
////import com.google.common.collect.Table.Cell;
//import com.routeye.framework.config.ConfigReader;
//import com.routeye.framework.models.ClientRequest;
//import com.routeye.framework.pages.LoginPage;
//import com.routeye.framework.pages.NavigationBar;
//import com.routeye.framework.pages.client.AddClientPage;
//import com.routeye.framework.pages.client.ClientListPage;
//import com.routeye.framework.pages.common.BaseListPage;
//import com.routeye.framework.utils.DownloadUtils;
//import com.routeye.framework.utils.ExportVerifier;
//
//import org.testng.Assert;
//import org.testng.SkipException;
//import org.testng.annotations.BeforeClass;
//import org.testng.annotations.DataProvider;
//import org.testng.annotations.Test;
//
//import java.nio.file.Path;
//import java.util.Collections;
//import java.util.Comparator;
//import java.util.List;
//import java.util.Set;
//import java.util.stream.Collectors;
//import org.testng.asserts.SoftAssert;
//import org.apache.poi.ss.usermodel.*;
//import org.apache.pdfbox.pdmodel.PDDocument;
//import org.apache.pdfbox.text.PDFTextStripper;
//
//import java.util.Arrays;
//
///**
// * Settings -> Clients module: creation, search, sorting, filtering, export,
// * pagination and negative cases.
// *
// * Every test logs in with the saved session, opens Settings -> Clients and works
// * on whatever clients already exist (values are read from the table at run time,
// * nothing is hard-coded), so it runs the same on dev and UAT.
// */
//public class _2ClientModuleTest extends BaseTest {
//
//    private static final String COL_ID = "CLIENT ID";
//    private static final String COL_NAME = "CLIENT NAME";
//    private static final String COL_CONTACT = "CONTACT NAME";
//    private static final String COL_CONTACT_NO = "CONTACT NO";
//
//    private ClientListPage clientList;
//
//    /** Runs after BaseTest.setUp (superclass @BeforeMethod methods run first). */
//    @BeforeClass(alwaysRun = true)  
//    public void openClientsPage() {
//        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
//                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
//        new NavigationBar(driver).goToSettings();
//        clientList = new ClientListPage(driver).goToClientsTab();
//        clientList.waitForTableLoaded();
//        clientList.resetSearchIfNeeded();
//    }
//
//    // label shown in the report, header text(s) in the table ('|' separates alternative names). 
//    @DataProvider(name = "clientColumns")
//    public Object[][] clientColumns() {
//        return new Object[][]{
//                {"Client ID", "CLIENT ID"},
//                {"Client Name", "CLIENT NAME"},
//                {"Contact Name", "CONTACT NAME"},
//                {"Email ID", "EMAIL ID|EMAIL"},
//                {"Contact No", "CONTACT NO|CONTACT NUMBER|PHONE|Contact"},
//                {"PAN Number", "PAN|PAN NUMBER|PAN NO"},
//                {"Aadhar Number", "AADHAR|AADHAAR|AADHAR NUMBER|AADHAR NO"},
//                {"GST Number", "GST|GST NUMBER|GST NO"},
//                {"State Name", "STATE|STATE NAME"},
//                {"City Name", "CITY|CITY NAME"}
//        };
//    }
//    
//   
//    
//    // ==================================================================
//    // 1. Client creation (integrated with search)
//    // ==================================================================
//    
//    @Test(priority = 1,description = "Create a client, then find it through the search box")
//    public void createClientAndFindItBySearch() {
//        String suffix = String.valueOf(System.currentTimeMillis());
//        String clientName = ConfigReader.get("client.name") + "-" + suffix.substring(suffix.length() - 4);
//        String contactNo = "9" + suffix.substring(suffix.length() - 9);
//
//        AddClientPage addClientPage = clientList.clickAdd();
//        addClientPage.fillAndSubmit(new ClientRequest()
//                .setClientName(clientName)
//                .setContactName(ConfigReader.get("client.contact.name"))
//                .setEmail(ConfigReader.get("client.email"))
//                .setContactNo(contactNo)
//                .setPanNumber(ConfigReader.get("client.pan.number"))
//                .setAadharNumber(ConfigReader.get("client.adhar.number"))
//                .setGstNumber(ConfigReader.get("client.gst.number"))
//                .setStateName(ConfigReader.get("client.state"))
//                .setCityName(ConfigReader.get("client.city"))
//                .setStatus(ConfigReader.get("client.status")));
//
//        //clientList.goToClientsTab().waitForTableLoaded();
//          clientList.searchClient(clientName);
//
//        List<String> names = clientList.getColumnValues(COL_NAME);
//        Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new client: " + names);
//        Assert.assertEquals(names.get(0), clientName, "Created client not found via search");
//    } 
//        
//   //================================================================================================== 
//   // 2 Searching (All Module Search with negative test senario
//  //===================================================================================================		   
//  
//    @Test(priority = 2, dataProvider = "clientColumns",
//            description = "Searching a value taken from each column returns that client")
//    public void searchByColumnValue(String label, String column) {
//        if (!clientList.hasColumn(column)) {
//        	
//            throw new SkipException("Column '" + label + "' is not in the table. Show it with the Columns "
//                    + "button, or correct the header name in the clientColumns data provider.");
//        }
//
//        // 1) always start from the full, unsearched list
//        clientList.clearSearch();
//        clientList.waitForTableToSettle();
//        String value = clientList.firstUsableValue(column);
//    
//        // 2 Everything on screen before searching (used to work out the expected count)
//        List<String> allRowsBefore = clientList.getRowTexts();
//        int totalBefore = clientList.getPaginationSummary()[2];
//        List<String> idsBefore = clientList.getColumnValues(COL_ID);
//        
//        // 3 search and check the row
//        clientList.searchClient(value);
//        clientList.assertAllRowsContain(value);
//        Assert.assertTrue(clientList.getColumnValues(column).contains(value),
//                label + ": searched value '" + value + "' is missing from the results");
//
//        
//        // 4---- result count check ----
//        int[] summary = clientList.getPaginationSummary();   // {from, to, total} from "Showing a-b of n"
//        int shownCount = clientList.getRowCount();           // rows really on screen
//        int totalText = summary[2];                          // the "of n" number
//        
//        Assert.assertEquals(shownCount, summary[1] - summary[0] + 1,
//                label + ": rows on screen differ from the 'Showing a-b' text");
//        
//
//        //5- If the whole list fitted on one page before searching, we can count the expected matches ourselves
//        if (allRowsBefore.size() == totalBefore) {
//            int expected = (int) allRowsBefore.stream()
//                    .filter(r -> r.toLowerCase().contains(value.toLowerCase()))
//                    .count();
//            System.out.println(label + " | searched '" + value + "' | 'of n' = " + totalText
//                    + " | rows shown = " + shownCount + " | expected = " + expected);
//
//            Assert.assertEquals(totalText, expected,
//                    label + ": 'of n' count differs from the matching rows in the full list");
//            Assert.assertEquals(shownCount, expected,
//                    label + ": rows shown differ from the matching rows in the full list");
//           
//        }
//
//        clientList.assertAllRowsContain(value);
//        Assert.assertTrue(clientList.getColumnValues(column).contains(value),
//                label + ": searched value '" + value + "' is missing from the results");
//    }  
//    
//    
//    @Test(priority = 3,description = "Search by part of a client name returns only matching rows")
//    public void searchByPartialClientName() {
//        String name = clientList.firstUsableValue(COL_NAME);
//        String partial = name.substring(0, Math.max(3, name.length() / 2));
//
//        clientList.searchClient(partial);
//
//        Assert.assertTrue(clientList.getRowCount() > 0, "No rows for partial term '" + partial + "'");
//        clientList.assertAllRowsContain(partial);
//    }
//
//    @Test(priority = 4,description = "Search ignores letter case")
//    public void searchIsCaseInsensitive() {
//        String name = clientList.firstUsableValue(COL_NAME);
//
//        clientList.searchClient(name.toUpperCase());
//
//        Assert.assertTrue(clientList.getColumnValues(COL_NAME).contains(name),
//                "Upper-case search did not find '" + name + "'");
//        clientList.clearSearch();
//        clientList.waitForTableToSettle();
//    }
//
//    
//    @Test(priority = 5,description = "Clearing the search box brings back the full list")
//    public void clearingSearchRestoresFullList() {
//        List<String> original = clientList.getRowTexts();
//        //String name = clientList.firstUsableValue(COL_NAME);
//        String value = clientList.firstUsableValue(COL_NAME);
//        clientList.searchClient(value);
//        clientList.clearSearch();
//        clientList.waitForTableToSettle();
//
//        Assert.assertEquals(clientList.getRowTexts(), original, "List not restored after clearing search");
//    }
//   
//    //=============Negative tests
//   
//    @DataProvider(name = "noMatchSearchTerms")
//    public Object[][] noMatchSearchTerms() {
//        return new Object[][]{
//                {"NoSuchClient-ZZ-99999"},
//                {"!@#$%^&*()"},
//                {"' OR 1=1 --"}
//        };
//    }
//
//    @Test(priority = 6,dataProvider = "noMatchSearchTerms", description = "Search with no match shows no rows and the page keeps working")
//    public void searchWithNoMatchShowsNoRows(String term) {
//        clientList.searchClient(term);
//
//        Assert.assertEquals(clientList.getRowCount(), 0, "Rows shown for a term that should match nothing: " + term);
//
//        // page must still be usable: clearing the search brings the data back
//        clientList.clearSearch();
//        Assert.assertTrue(clientList.getRowCount() > 0, "List did not recover after clearing search '" + term + "'");
//    }
//    
//    
//
//    // ==================================================================
//    // 3. Sorting
//    // ==================================================================
//
//    @Test(priority = 7,dataProvider = "clientColumns", description = "Column sorts ascending and descending")
//    public void sortAscendingAndDescending(String label, String column) {
//    	
//    	        if (!clientList.hasColumn(column)) {
//    	        	
//    	            throw new SkipException("Column '" + label + "' is not in the table. Show it with the Columns "
//    	                    + "button, or correct the header name in the clientColumns data provider.");
//    	        }
//        List<String> values = clientList.getColumnValues(column);
//        long distinct = values.stream().map(String::toLowerCase).distinct().count();
//        if (distinct < 2) {
//            throw new SkipException("Need at least 2 different values in '" + column
//                    + "' to verify sorting (found " + values + ")");
//        }
//
//        Assert.assertTrue(clickSortUntil(column, true),
//                column + ": ascending order never reached. Last values: " + clientList.getColumnValues(column));
//        Assert.assertTrue(clickSortUntil(column, false),
//                column + ": descending order never reached. Last values: " + clientList.getColumnValues(column));
//    }
//
//    // Sort icons often cycle (none -> asc -> desc), so click up to 3 times looking for the order. 
//    private boolean clickSortUntil(String column, boolean ascending) {
//        for (int i = 0; i < 3; i++) {
//            clientList.clickSort(column);
//            if (BaseListPage.isSorted(clientList.getColumnValues(column), ascending)) {
//                return true;
//            }
//        }
//        return false;
//    }
//    
//     
//    // ==================================================================
//    // 4. Filtering
//    // ==================================================================
//
//    //Filter All Column One by One  
//    @Test(priority = 8,dataProvider = "clientColumns", description = "Column filter keeps only matching rows")
//    public void filterByColumn(String label,String column) {
//        List<String> before = clientList.getColumnValues(column);
//        String value = clientList.firstUsableValue(column);
//
//        clientList.applyColumnFilter(column, value);
//
//        List<String> after = clientList.getColumnValues(column);
//        Assert.assertFalse(after.isEmpty(), column + ": no rows after filtering by '" + value + "'");
//        Assert.assertTrue(after.size() <= before.size(), column + ": filter increased the row count");
//        for (String v : after) {
//            Assert.assertTrue(v.toLowerCase().contains(value.toLowerCase()),
//                    column + ": row '" + v + "' does not match filter '" + value + "'");
//        }
//        clientList.cancelApplyFilter(); 
//    }    
//    
//    @Test(priority = 9, dataProvider = "clientColumns",
//            description = "Every value in a column's filter list filters the table correctly")
//    public void filterAllOptionsOfColumn(String label, String column) {
//        if (!clientList.hasColumn(column)) {
//            throw new SkipException("Column '" + label + "' is not in the table.");
//        }
//
//        //clientList.clearSearch();                 // start from the full list
//        clientList.waitForTableToSettle();
//        int originalTotal = clientList.getPaginationSummary()[2];
//
//        List<ClientListPage.FilterOption> options = clientList.getFilterOptions(column);
//        Assert.assertFalse(options.isEmpty(), label + ": the filter list has no values");
//
//        SoftAssert soft = new SoftAssert();    // report every bad option, not only the first
//        if (options.stream().allMatch(o -> o.count >= 0)) {
//            int countSum = options.stream().mapToInt(o -> o.count).sum();
//            soft.assertEquals(countSum, originalTotal,
//                    label + ": counts in the filter list do not add up to the number of clients");
//        }
//
//        for (ClientListPage.FilterOption option : options) {
//            String what = label + " = '" + option.value + "'";
//            try {
//                clientList.applyColumnFilter(column, option.value);
//
//                List<String> values = clientList.getColumnValues(column);
//                int total = clientList.getPaginationSummary()[2];
//                boolean allMatch = !values.isEmpty() && values.stream().allMatch(v -> v.equals(option.value));
//                System.out.println("FILTER " + what + " | filter list count=" + option.count
//                        + " | 'of n'=" + total + " | rows shown=" + values.size() + " | all rows match=" + allMatch);
//
//                soft.assertTrue(allMatch, what + ": rows shown do not all have this value: " + values);
//                if (option.count >= 0) {
//                    soft.assertEquals(total, option.count,
//                            what + ": 'of n' differs from the count in the filter list");
//                }
//            } catch (RuntimeException e) {
//                soft.fail(what + ": " + e.getMessage());
//            }
//
//            try {
//                clientList.resetColumnFilter(column, originalTotal);
//            } catch (RuntimeException e) {
//                soft.fail(what + ": could not restore the full list - " + e.getMessage());
//                break;   // later options would start from a filtered table
//            }
//        }
//        soft.assertAll();
//    }
//    
//    
//    // Negative Senario Test Case (Filtering)
//    @Test(priority = 10, dataProvider = "clientColumns",
//            description = "A value that does not exist shows no options in the filter list")
//    public void filterWithNoMatchShowsNoOptions(String label,String column) {
//        List<String> rowsBefore = clientList.getRowTexts();
//
//        List<ClientListPage.FilterOption> options =
//                clientList.searchFilterOptions(column, "NoSuchValue-ZZ-99999");
//
//        Assert.assertTrue(options.isEmpty(),
//                column + ": the filter list shows values for a search that matches nothing: " + options);
//        Assert.assertEquals(clientList.getRowTexts(), rowsBefore,
//                column + ": the table changed although the popup was cancelled");
//    }
//
//
//    
//    // ==================================================================
//    // 5. Pagination
//    // ==================================================================
//    @Test(priority = 11,description = "'Showing a-b of n' text agrees with the rows on screen")
//    public void paginationSummaryMatchesRows() {
//        int[] s = clientList.getPaginationSummary();
//        int rows = clientList.getRowCount();
//
//        Assert.assertEquals(rows, s[1] - s[0] + 1, "Rows on screen differ from 'Showing " + s[0] + "-" + s[1] + "'");
//        Assert.assertTrue(s[1] <= s[2], "'to' is greater than total in 'Showing' text");
//    }
//
//    @Test(priority = 12,description = "Page count and Next/Previous button states are consistent")
//    public void paginationControlsReflectPageCount() {
//        int total = clientList.getPaginationSummary()[2];
//        int pageSize = Collections.max(clientList.getRowsPerPageOptions());
//        clientList.setRowsPerPage(pageSize);
//
//        int expectedPages = Math.max(1, (int) Math.ceil(total / (double) pageSize));
//        int pages = clientList.getTotalPages();
//        if (pages != -1) {
//            Assert.assertEquals(pages, expectedPages, "'of N' label disagrees with total/page size");
//        }
//        Assert.assertFalse(clientList.isPreviousPageButtonEnabled(), "Previous must be disabled on page 1");
//        Assert.assertEquals(clientList.isNextPageButtonEnabled(), expectedPages > 1,
//                "Next button state wrong for " + expectedPages + " page(s)");
//    }
//
//    @Test(priority = 13,description = "Changing rows-per-page limits the rows shown")
//    public void rowsPerPageLimitsTheTable() {
//        List<Integer> options = clientList.getRowsPerPageOptions();
//        Assert.assertFalse(options.isEmpty(), "No rows-per-page options found");
//
//        for (int size : options) {
//            clientList.setRowsPerPage(size);
//            int[] s = clientList.getPaginationSummary();
//            int rows = clientList.getRowCount();
//            Assert.assertTrue(rows <= size, "Page size " + size + " but " + rows + " rows shown");
//            Assert.assertEquals(rows, Math.min(size, s[2]), "Page size " + size + ": wrong row count for total " + s[2]);
//        }
//        
//        // "All" option: every client must be shown on one page
//        clientList.setRowsPerPageAll();
//        int[] all = clientList.getPaginationSummary();
//        int allRows = clientList.getRowCount();
//        Assert.assertEquals(allRows, all[2], "Page size All: " + allRows + " of " + all[2] + " clients shown");
//    }
//    
//    
//
//    @Test(priority = 14,description = "Next / Previous move between pages and show different rows")
//    public void nextAndPreviousPageNavigation() {
//        int smallest = Collections.min(clientList.getRowsPerPageOptions());
//        clientList.setRowsPerPage(smallest);
//        int total = clientList.getPaginationSummary()[2];
//        if (total <= smallest) {
//            throw new SkipException("Only " + total + " clients and smallest page size is " + smallest
//                    + " - everything fits on one page. Add more clients to exercise page navigation.");
//        }
//
//        List<String> page1 = clientList.getRowTexts();
//        clientList.clickNextPage();
//        List<String> page2 = clientList.getRowTexts();
//        Assert.assertNotEquals(page2, page1, "Page 2 shows the same rows as page 1");
//        Assert.assertEquals(clientList.getPaginationSummary()[0], smallest + 1, "Page 2 should start after page 1");
//        if (clientList.getCurrentPage() != -1) {
//            Assert.assertEquals(clientList.getCurrentPage(), 2, "Page box should show 2");
//        }
//
//        clientList.clickPreviousPage();
//        Assert.assertEquals(clientList.getRowTexts(), page1, "Previous did not return to page 1");
//    }
//
//    
//    
//   
//     // ==================================================================
//     // 6. Export (CSV / PDF)
//    // ==================================================================
//    
//    @DataProvider(name = "exportFormats")
//    public Object[][] exportFormats() {
//        return new Object[][]{
//                {"CSV", ".csv"},
//                {"PDF", ".pdf"},
//                {"EXCEL", ".xlsx"}
//        };
//    }
//    
//    
//    @Test(priority = 15, dataProvider = "exportFormats",
//            description = "Verify CSV, PDF and Excel exports contain valid data and all expected columns")
//    public void exportDownloadsValidFile(String format, String extension) throws Exception {
//        ExportVerifier.verifyExport(format, extension,
//                clientList::exportAs,                       // how this module triggers the export
//                clientList.getColumnValues(COL_ID),         // IDs on screen before exporting
//                clientList.getPaginationSummary()[2],       // total records ("of n")
//                clientColumns());                           // your {label, "HEADER|ALIAS"} rows
//    }
//   
//    
//    /*
//    
//    // ==================================================================
//    // Helpers
//    // ==================================================================
//
//    // First non-empty, non-"N/A" value in a column; skips the test if the table has none. 
//    private String clientList.firstUsableValue(String column) {
//        for (String v : clientList.getColumnValues(column)) {
//            if (!v.isEmpty() && !v.equalsIgnoreCase("N/A")) {
//                return v;
//            }
//        }
//        throw new SkipException("No client with a usable '" + column + "' value in the table - create one first");
//    }
//
//    private void clientList.assertAllRowsContain(String term) {
//        List<String> rows = clientList.getRowTexts();
//        Assert.assertFalse(rows.isEmpty(), "No rows returned for '" + term + "'");
//        for (String row : rows) {
//            Assert.assertTrue(row.toLowerCase().contains(term.toLowerCase()),
//                    "Row '" + row + "' does not contain search term '" + term + "'");
//        }
//    }
//
//    private static boolean BaseListPage.isSorted(List<String> values, boolean ascending) {
//        List<String> v = values.stream().filter(s -> !s.equalsIgnoreCase("N/A")).collect(Collectors.toList());
//        return isOrdered(v, String.CASE_INSENSITIVE_ORDER, ascending)
//                || isOrdered(v, Comparator.<String>naturalOrder(), ascending);
//    }
//
//    private static boolean isOrdered(List<String> v, Comparator<String> cmp, boolean ascending) {
//        for (int i = 1; i < v.size(); i++) {
//            int c = cmp.compare(v.get(i - 1), v.get(i));
//            if (ascending ? c > 0 : c < 0) {
//                return false;
//            }
//        }
//        return true;
//    }
//
//    // "Client ID", "client_id", "CLIENT ID" -> "CLIENTID" so header names compare loosely. 
//    private static String squash(String s) {
//        return s.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
//    }    */
//    
//}



package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.ClientRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.client.AddClientPage;
import com.routeye.framework.pages.client.ClientListPage;
import com.routeye.framework.utils.ExportVerifier;

import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;

/**
 * Settings -> Clients. Every check below is a one-line call into BaseListPage; only the
 * priority, data and the client-specific "create" test live here.
 */
public class _2ClientModuleTest extends BaseTest {

    private static final String COL_ID = "CLIENT ID";
    private static final String COL_NAME = "CLIENT NAME";

    private ClientListPage clientList;

    @BeforeClass(alwaysRun = true)
    public void openClientsPage() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));
        new NavigationBar(driver).goToSettings();
        clientList = new ClientListPage(driver).goToClientsTab();
        clientList.waitForTableLoaded();
        clientList.resetSearchIfNeeded();
    }

    // label shown in the report, header text(s) in the table ('|' separates alternative names)
    @DataProvider(name = "clientColumns")
    public Object[][] clientColumns() {
        return new Object[][]{
                {"Client ID", "CLIENT ID"},
                {"Client Name", "CLIENT NAME"},
                {"Contact Name", "CONTACT NAME"},
                {"Email ID", "EMAIL ID|EMAIL"},
                {"Contact No", "CONTACT NO|CONTACT NUMBER|PHONE|Contact"},
                {"PAN Number", "PAN|PAN NUMBER|PAN NO"},
                {"Aadhar Number", "AADHAR|AADHAAR|AADHAR NUMBER|AADHAR NO"},
                {"GST Number", "GST|GST NUMBER|GST NO"},
                {"State Name", "STATE|STATE NAME"},
                {"City Name", "CITY|CITY NAME"}
        };
    }

    @DataProvider(name = "noMatchSearchTerms")
    public Object[][] noMatchSearchTerms() {
        return new Object[][]{{"NoSuchClient-ZZ-99999"}, {"!@#$%^&*()"}, {"' OR 1=1 --"}};
    }

    @DataProvider(name = "exportFormats")
    public Object[][] exportFormats() {
        return new Object[][]{{"CSV", ".csv"}, {"PDF", ".pdf"}, {"EXCEL", ".xlsx"}};
    }

    // ---- 1. Create (client-specific) ----

    @Test(priority = 1, description = "Create a client, then find it through the search box")
    public void createClientAndFindItBySearch() {
        String suffix = String.valueOf(System.currentTimeMillis());
        String clientName = ConfigReader.get("client.name") + "-" + suffix.substring(suffix.length() - 4);
        String contactNo = "9" + suffix.substring(suffix.length() - 9);

        AddClientPage addClientPage = clientList.clickAdd();
        addClientPage.fillAndSubmit(new ClientRequest()
                .setClientName(clientName)
                .setContactName(ConfigReader.get("client.contact.name"))
                .setEmail(ConfigReader.get("client.email"))
                .setContactNo(contactNo)
                .setPanNumber(ConfigReader.get("client.pan.number"))
                .setAadharNumber(ConfigReader.get("client.adhar.number"))
                .setGstNumber(ConfigReader.get("client.gst.number"))
                .setStateName(ConfigReader.get("client.state"))
                .setCityName(ConfigReader.get("client.city"))
                .setStatus(ConfigReader.get("client.status")));

        clientList.search(clientName);

        List<String> names = clientList.getColumnValues(COL_NAME);
        Assert.assertEquals(names.size(), 1, "Expected exactly one match for the new client: " + names);
        Assert.assertEquals(names.get(0), clientName, "Created client not found via search");
    }

    // ---- 2. Searching ----

    @Test(priority = 2, dataProvider = "clientColumns",
            description = "Searching a value taken from each column returns that client")
    public void searchByColumnValue(String label, String column) {
        clientList.verifySearchByColumnValue(label, column);
    }

    @Test(priority = 3, description = "Search by part of a client name returns only matching rows")
    public void searchByPartialClientName() {
        clientList.verifySearchByPartialName(COL_NAME);
    }

    @Test(priority = 4, description = "Search ignores letter case")
    public void searchIsCaseInsensitive() {
        clientList.verifySearchIsCaseInsensitive(COL_NAME);
    }

    @Test(priority = 5, description = "Clearing the search box brings back the full list")
    public void clearingSearchRestoresFullList() {
        clientList.verifyClearingSearchRestoresFullList(COL_NAME);
    }

    @Test(priority = 6, dataProvider = "noMatchSearchTerms",
            description = "Search with no match shows no rows and the page keeps working")
    public void searchWithNoMatchShowsNoRows(String term) {
        clientList.verifySearchWithNoMatchShowsNoRows(term);
    }

    // ---- 3. Sorting ----

    @Test(priority = 7, dataProvider = "clientColumns", description = "Column sorts ascending and descending")
    public void sortAscendingAndDescending(String label, String column) {
        clientList.verifySortAscendingAndDescending(label, column);
    }

    // ---- 4. Filtering ----

    @Test(priority = 8, dataProvider = "clientColumns", description = "Column filter keeps only matching rows")
    public void filterByColumn(String label, String column) {
        clientList.verifyFilterByColumn(label, column);
    }

    @Test(priority = 9, dataProvider = "clientColumns",
            description = "Every value in a column's filter list filters the table correctly")
    public void filterAllOptionsOfColumn(String label, String column) {
        clientList.verifyFilterAllOptionsOfColumn(label, column);
    }

    @Test(priority = 10, dataProvider = "clientColumns",
            description = "A value that does not exist shows no options in the filter list")
    public void filterWithNoMatchShowsNoOptions(String label, String column) {
        clientList.verifyFilterWithNoMatchShowsNoOptions(label, column);
    }

    // ---- 5. Pagination ----

    @Test(priority = 11, description = "'Showing a-b of n' text agrees with the rows on screen")
    public void paginationSummaryMatchesRows() {
        clientList.verifyPaginationSummaryMatchesRows();
    }

    @Test(priority = 12, description = "Page count and Next/Previous button states are consistent")
    public void paginationControlsReflectPageCount() {
        clientList.verifyPaginationControlsReflectPageCount();
    }

    @Test(priority = 13, description = "Changing rows-per-page limits the rows shown")
    public void rowsPerPageLimitsTheTable() {
        clientList.verifyRowsPerPageLimitsTheTable();
    }

    @Test(priority = 14, description = "Next / Previous move between pages and show different rows")
    public void nextAndPreviousPageNavigation() {
        clientList.verifyNextAndPreviousPageNavigation();
    }

    // ---- 6. Export ----

    @Test(priority = 15, dataProvider = "exportFormats",
            description = "Verify CSV, PDF and Excel exports contain valid data and all expected columns")
    public void exportDownloadsValidFile(String format, String extension) throws Exception {
        ExportVerifier.verifyExport(format, extension,
                clientList::exportAs,
                clientList.getColumnValues(COL_ID),
                clientList.getPaginationSummary()[2],
                clientColumns());
    }
}








