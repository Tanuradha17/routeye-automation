//package com.routeye.framework.pages.client;
//
//import com.routeye.framework.config.ConfigReader;
//import com.routeye.framework.pages.BasePage;
//import org.openqa.selenium.By;
//import org.openqa.selenium.ElementClickInterceptedException;
//import org.openqa.selenium.JavascriptExecutor;
//import org.openqa.selenium.Keys;
//import org.openqa.selenium.NoSuchElementException;
//import org.openqa.selenium.StaleElementReferenceException;
//import org.openqa.selenium.TimeoutException;
//import org.openqa.selenium.WebDriver;
//import org.openqa.selenium.WebElement;
//import org.openqa.selenium.support.ui.ExpectedConditions;
//import org.openqa.selenium.support.ui.Select;
//import org.openqa.selenium.support.ui.WebDriverWait;
//
//import java.time.Duration;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.concurrent.atomic.AtomicInteger;
//import java.util.concurrent.atomic.AtomicReference;
//import java.util.function.Supplier;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//import java.util.LinkedHashMap;
//import java.util.Map;
//
////
// * Settings -> Clients list page.
// *
// * Covers: open Add form, table reading, search, column sort, column filter,
// * export, and pagination.
// *
// * NOTE ON LOCATORS: the table / search / sort / funnel / export / "Showing x-y of z"
// * locators come from the screenshots and DevTools you shared. The FILTER POPUP
// * (input + Apply/Clear buttons), the EXPORT FORMAT MENU and the PAGINATION
// * BUTTONS were not visible in any screenshot, so those locators are best guesses -
// * they are grouped in the "UNVERIFIED LOCATORS" block below. If one of those tests
// * fails with "not found", that block is the only place you need to touch.
// 
//public class ClientListPage extends BasePage {
//
//    // ------------------------------------------------------------------
//    // Existing locators
//    // ------------------------------------------------------------------
//    private final By clientsTab = By.cssSelector("div[role='tab'][data-tab-label='Clients']");
//    private final By addButton = By.xpath("//button[normalize-space()='+ Add']");
//
//    // ------------------------------------------------------------------
//    // Table / search / export (visible in screenshots)
//    // ------------------------------------------------------------------
//    private static final By HEADER_CELLS = By.xpath("//table//thead//th");
//    private static final By BODY_ROWS = By.xpath("//table//tbody//tr");
//    private final By searchInput = By.xpath("//input[@placeholder='Search for client']");
//    private final By exportButton = By.xpath("//button[normalize-space()='Export']");
//    private final By showingText = By.xpath("//*[contains(normalize-space(text()),'Showing')]");
//    
//    
//     // Column-filter popup: a fixed-position box with a "Search values..." input, a Select All /
//    // Deselect All link, a scrollable list of checkbox labels ("CLT0001 (1)") and Cancel / Apply.
//     
//    private static final String FILTER_POPUP_XPATH =
//            "//div[contains(@class,'fixed') and .//input[contains(@placeholder,'Search values')]]";
//    private static final By FILTER_POPUP = By.xpath(FILTER_POPUP_XPATH);
//    private static final By FILTER_SEARCH_INPUT = By.xpath(FILTER_POPUP_XPATH
//            + "//input[contains(@placeholder,'Search values')]");
//    private static final By FILTER_OPTIONS = By.xpath(FILTER_POPUP_XPATH
//            + "//label[.//input[@type='checkbox']]");
//    private static final By FILTER_SELECT_TOGGLE = By.xpath(FILTER_POPUP_XPATH
//            + "//*[normalize-space()='Select All' or normalize-space()='Deselect All']");
//    private static final By FILTER_APPLY_BUTTON = By.xpath(FILTER_POPUP_XPATH
//            + "//button[normalize-space()='Apply']");
//    private static final By FILTER_CANCEL_BUTTON = By.xpath(FILTER_POPUP_XPATH
//            + "//button[normalize-space()='Cancel']");
//    /** "CLT0001 (1)" -> value "CLT0001", count 1 */
//    private static final Pattern OPTION_TEXT = Pattern.compile("^(.*?)\\s*\\((\\d+)\\)$");
//    
//    private static final By CLEAR_ALL_FILTER = By.xpath("//button[normalize-space()='CLEAR ALL FILTERS']");
//    
//  //button[normalize-space()='CLEAR ALL FILTERS']
//
//    
//    // "of 1" label next to the page-number box. 
//    private static final String TOTAL_PAGES_LABEL_XPATH =
//            "//*[starts-with(normalize-space(text()),'of ') and string-length(normalize-space(text()))<=9]";
//   
//    private static final By TOTAL_PAGES_LABEL = By.xpath(TOTAL_PAGES_LABEL_XPATH);
//    
//    private static final By PAGE_NUMBER_INPUT = By.xpath(
//            "//*[normalize-space(text())='Page']/following::input[1]");
//    
//    // The <select> (or custom combobox) next to "Rows per page:". 
//    private static final By ROWS_PER_PAGE_NATIVE = By.xpath(
//            "//*[contains(normalize-space(text()),'Rows per page')]/following::select[1]");
//    private static final By ROWS_PER_PAGE_CUSTOM = By.xpath(
//            "//*[contains(normalize-space(text()),'Rows per page')]/following::*[@role='combobox' or self::button][1]");
//    
//    
//    /** Chooses the "All" entry of the Rows per page list (10, 25, 50, 100, All). */
//    public ClientListPage setRowsPerPageAll() {
//        List<String> before = getRowTexts();
//        WebElement nativeSelect = firstDisplayed(ROWS_PER_PAGE_NATIVE, 3);
//        if (nativeSelect == null) {
//            throw new NoSuchElementException("'Rows per page' select not found - update ROWS_PER_PAGE_NATIVE.");
//        }
//        new Select(nativeSelect).selectByVisibleText("All");
//        waitForTableChange(before);
//        return this;
//    }
//    
//  
//    
//
//    private static final Pattern SHOWING = Pattern.compile(
//            "Showing\\s+(\\d+)(?:\\s*-\\s*(\\d+))?\\s+of\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
//
//    /** Nesting counter so quietly() can be called from inside quietly(). */
//    private int quietDepth = 0;
//
//    public ClientListPage(WebDriver driver) {
//        super(driver);
//    }
//
//    // ==================================================================
//    // Navigation (existing)
//    // ==================================================================
//    public ClientListPage goToClientsTab() {
//        click(clientsTab);
//        return this;
//    }
//
//    public AddClientPage clickAdd() {
//        click(addButton);
//        return new AddClientPage(driver);
//    }
//
//    /** Returns true if a client with this exact name appears in the list. */
//    public boolean isClientPresent(String clientName) {
//        By clientRow = By.xpath("//*[normalize-space(text())='" + clientName + "']");
//        try {
//            new WebDriverWait(driver, Duration.ofSeconds(10))
//                    .until(ExpectedConditions.visibilityOfElementLocated(clientRow));
//            return true;
//        } catch (Exception e) {
//            return false;
//        }
//    }
//
//    // ==================================================================
//    // Table reading
//    // ==================================================================
//
//    // Waits for the first data to appear (if any) and for the table to stop changing. 
//    public ClientListPage waitForTableLoaded() {
//        quietly(() -> {
//            try {
//                new WebDriverWait(driver, Duration.ofSeconds(5))
//                        .pollingEvery(Duration.ofMillis(300))
//                        .ignoring(StaleElementReferenceException.class)
//                        .until(d -> !readRows().isEmpty());
//            } catch (TimeoutException ignored) {
//                // genuinely empty table - fine
//            }
//            return null;
//        });
//        return waitForTableToSettle();
//    }
//
//    // Waits until two consecutive reads of the table are identical. 
//    public ClientListPage waitForTableToSettle() {
//        quietly(() -> {
//            AtomicReference<List<String>> last = new AtomicReference<>();
//            AtomicInteger stable = new AtomicInteger();
//            new WebDriverWait(driver, Duration.ofSeconds(5))
//                    .pollingEvery(Duration.ofMillis(400))
//                    .ignoring(StaleElementReferenceException.class)
//                    .until(d -> {
//                        List<String> now = readRows();
//                        if (now.equals(last.get())) {
//                            stable.incrementAndGet();
//                        } else {
//                            stable.set(0);
//                            last.set(now);
//                        }
//                        return stable.get() >= 2;
//                    });
//            return null;
//        });
//        return this;
//    }
//
//    /** Text of every real data row (the "no data" placeholder row is ignored). */
//    public List<String> getRowTexts() {
//        return quietly(this::readRows);
//    }
//
//    public int getRowCount() {
//        return getRowTexts().size();
//    }
//
//    /** Values of one column for all rows currently shown, e.g. getColumnValues("CLIENT NAME"). */
//    public List<String> getColumnValues(String headerName) {
//        return quietly(() -> {
//            int idx = columnIndex(headerName);
//            int headerCount = driver.findElements(HEADER_CELLS).size();
//            for (int attempt = 1; ; attempt++) {
//                try {
//                    List<String> out = new ArrayList<>();
//                    for (WebElement row : driver.findElements(BODY_ROWS)) {
//                        List<WebElement> cells = row.findElements(By.tagName("td"));
//                        if (cells.size() < headerCount) {
//                            continue; // placeholder row
//                        }
//                        out.add(cells.get(idx - 1).getText().trim());
//                    }
//                    return out;
//                } catch (StaleElementReferenceException e) {
//                    if (attempt == 3) {
//                        throw e;
//                    }
//                }
//            }
//        });
//    }
//
//    /** 1-based position of a column header (case/whitespace-insensitive). */
//    public int getColumnIndex(String headerName) {
//        return quietly(() -> columnIndex(headerName));
//    }
//    
//    private int columnIndex(String headerSpec) {
//        List<WebElement> headers = driver.findElements(HEADER_CELLS);
//        List<String> texts = new ArrayList<>();
//        for (WebElement h : headers) {
//            texts.add(normalizeHeader(h.getAttribute("textContent")));
//        }
//        String[] options = headerSpec.split("\\|");
//        for (String option : options) {              // 1) exact match first
//            String wanted = normalizeHeader(option);
//            for (int i = 0; i < texts.size(); i++) {
//                if (texts.get(i).equals(wanted)) {
//                    return i + 1;
//                }
//            }
//        }
//        for (String option : options) {              // 2) then a whole-word match
//            Pattern wholeWord = Pattern.compile("\\b" + Pattern.quote(normalizeHeader(option)) + "\\b");
//            for (int i = 0; i < texts.size(); i++) {
//                if (wholeWord.matcher(texts.get(i)).find()) {
//                    return i + 1;
//                }
//            }
//        }
//        throw new NoSuchElementException("Column header not found: " + headerSpec);
//    }
//
//    /** True if the table currently shows a column matching this header. */
//    public boolean hasColumn(String headerSpec) {
//        return quietly(() -> {
//            try {
//                columnIndex(headerSpec);
//                return true;
//            } catch (NoSuchElementException e) {
//                return false;
//            }
//        });
//    }
//
//    private static String normalizeHeader(String s) {
//        return s == null ? "" : s.replaceAll("\\s+", " ").trim().toUpperCase();
//    }
//
//    private List<String> readRows() {
//        for (int attempt = 1; ; attempt++) {
//            try {
//                List<String> out = new ArrayList<>();
//                int headerCount = Math.max(driver.findElements(HEADER_CELLS).size(), 1);
//                for (WebElement row : driver.findElements(BODY_ROWS)) {
//                    if (row.findElements(By.tagName("td")).size() < headerCount) {
//                        continue; // "no data" placeholder row
//                    }
//                    out.add(row.getText().replace('\n', ' ').trim());
//                }
//                return out;
//            } catch (StaleElementReferenceException e) {
//                if (attempt == 3) {
//                    throw e;
//                }
//            }
//        }
//    }
//
//    
//    // ==================================================================
//    // Search
//    // ==================================================================
//    public ClientListPage searchClient(String text) {
//        List<String> before = getRowTexts();
//        WebElement box = waitUtils.waitForVisible(searchInput);
//        replaceText(box, text);
//        waitForTableChange(before);
//        return this;
//    }
//
//    public ClientListPage clearSearch() {
//        List<String> before = getRowTexts();
//        replaceText(waitUtils.waitForVisible(searchInput), "");
//        waitForTableChange(before);
//        return this;
//    }
//    
//    // Current text in the search box. 
//    public String getSearchText() {
//        return waitUtils.waitForVisible(searchInput).getAttribute("value");
//    }
//    
//    
//    /** Empties the search box if it has text (the app remembers the last search between runs). */
//    public ClientListPage resetSearchIfNeeded() {
//        WebElement box = waitUtils.waitForVisible(searchInput);
//        String current = box.getAttribute("value");
//        if (current != null && !current.isEmpty()) {
//            clearSearch();
//        }
//        return this;
//    }
//
//    // ==================================================================
//    // Sorting
//    // ==================================================================
//
//    /** Clicks the sort icon of a column once (cycle order is decided by the app). */
//    public ClientListPage clickSort(String headerName) {
//        int idx = getColumnIndex(headerName);
//        List<String> before = getRowTexts();
//        By sortButton = By.xpath("(//table//thead//th)[" + idx + "]//button[1]");
//        safeClick(waitUtils.waitForClickable(sortButton));
//        waitForTableChange(before);
//        return this;
//    }
//    
//    
// // ==================================================================
// // Column filter (popup: search box, checkbox list, Cancel / Apply)
// // ==================================================================
//
// /** One entry of a column's filter list, e.g. value "CLT0001" with the "(1)" count next to it. */
// public static class FilterOption {
//     public final String value;
//     /** Number shown in brackets, or -1 if the list shows none. */
//     public final int count;
//
//     FilterOption(String value, int count) {
//         this.value = value;
//         this.count = count;
//     }
//
//     @Override
//     public String toString() {
//         return value + " (" + count + ")";
//     }
// }
//
// /** Every value offered in the column's filter list (the list is scrolled so none are missed). */
// public List<FilterOption> getFilterOptions(String headerName) {
//     openFilterPopup(headerName);
//     List<FilterOption> options = readAllFilterOptions();
//     cancelFilterPopup();
//     return options;
// }
//
// // Values still offered after typing text in "Search values..."; the popup is cancelled afterwards. 
// public List<FilterOption> searchFilterOptions(String headerName, String text) {
//     openFilterPopup(headerName);
//     typeInFilterSearch(text);
//     List<FilterOption> options = readAllFilterOptions();
//     cancelFilterPopup();
//     return options;
// }
//
// /** Opens the popup, searches the value, ticks its checkbox and clicks Apply. */
// public ClientListPage applyColumnFilter(String headerName, String value) {
//     List<String> before = getRowTexts();
//     openFilterPopup(headerName);
//     typeInFilterSearch(value);
//
//     WebElement label = findFilterOption(value);
//     if (label == null) {
//         cancelFilterPopup();
//         throw new NoSuchElementException("No filter option '" + value + "' in column " + headerName);
//     }
//     WebElement checkbox = label.findElement(By.xpath(".//input[@type='checkbox']"));
//     if (!checkbox.isSelected()) {   // typing in the search box may already tick it
//         safeClick(label);
//     }
//     clickFilterApply();
//     waitForTableChange(before);
//     return this;
// }
//
// /** Opens the popup, unticks everything (Deselect All) and clicks Apply. */
// public ClientListPage clearColumnFilter(String headerName) {
//     List<String> before = getRowTexts();
//     openFilterPopup(headerName);
//     WebElement toggle = firstDisplayed(FILTER_SELECT_TOGGLE, 2);
//     if (toggle != null && toggle.getText().trim().equalsIgnoreCase("Deselect All")) {
//         safeClick(toggle);
//     }
//     clickFilterApply();
//     waitForTableChange(before);
//     return this;
// }
//
// /**
//  * Clears the column filter and checks the full list is back. If the popup does not restore
//  * it, the page is refreshed as a fallback.
//  */
// public ClientListPage resetColumnFilter(String headerName, int expectedTotal) {
//     clearColumnFilter(headerName);
//     if (getPaginationSummary()[2] != expectedTotal) {
//         System.out.println("Clearing the filter in the popup did not restore " + expectedTotal
//                 + " rows - refreshing the page instead");
//         driver.navigate().refresh();
//         waitForTableLoaded();
//         if (getPaginationSummary()[2] != expectedTotal) {
//             throw new IllegalStateException("Could not restore the full list (" + expectedTotal
//                     + " rows) after filtering column " + headerName);
//         }
//     }
//     return this;
// }
//
// // ---- filter popup helpers ----
//
// private void openFilterPopup(String headerName) {
//     int idx = getColumnIndex(headerName);
//     cancelFilterPopup(); // close a popup left open by an earlier step
//
//     By funnel = By.xpath("(//table//thead//th)[" + idx + "]//button[.//*[name()='svg' "
//             + "and (contains(@class,'funnel') or contains(@class,'filter'))]]");
//     By fallback = By.xpath("(//table//thead//th)[" + idx + "]//button[2]");
//     WebElement btn = firstDisplayed(funnel, 3);
//     if (btn == null) {
//         btn = firstDisplayed(fallback, 3);
//     }
//     if (btn == null) {
//         throw new NoSuchElementException("Filter icon not found for column " + headerName);
//     }
//     safeClick(btn);
//     if (firstDisplayed(FILTER_POPUP, 5) == null) {
//         throw new NoSuchElementException("Filter popup did not open for column " + headerName);
//     }
// }
//
// private void cancelFilterPopup() {
//     WebElement cancel = firstDisplayed(FILTER_CANCEL_BUTTON, 1);
//     if (cancel != null) {
//         safeClick(cancel);
//         waitForFilterPopupToClose();
//     }
// }
//
// public void cancelApplyFilter()
// {
//	 WebElement cancelFilter = firstDisplayed(CLEAR_ALL_FILTER, 1);
//	 if (cancelFilter != null) {
//         safeClick(cancelFilter);
//	 }
// }
// 
// private void clickFilterApply() {
//     WebElement apply = firstDisplayed(FILTER_APPLY_BUTTON, 3);
//     if (apply == null) {
//         throw new NoSuchElementException("Apply button not found in the filter popup");
//     }
//     safeClick(apply);
//     waitForFilterPopupToClose();
// }
//
// private void typeInFilterSearch(String text) {
//     WebElement input = firstDisplayed(FILTER_SEARCH_INPUT, 3);
//     if (input == null) {
//         throw new NoSuchElementException("'Search values...' box not found in the filter popup");
//     }
//     replaceText(input, text);
//     waitForFilterOptionsToSettle();
// }
//
// /** The option whose value is exactly this text (the visible list is already narrowed by the search). */
// private WebElement findFilterOption(String value) {
//     return quietly(() -> {
//         for (WebElement label : driver.findElements(FILTER_OPTIONS)) {
//             try {
//                 if (parseOption(label.getText()).value.equals(value)) {
//                     return label;
//                 }
//             } catch (StaleElementReferenceException ignored) {
//                 // list re-rendered - skip, the caller's search already narrowed it
//             }
//         }
//         return null;
//     });
// }
//
// /** Reads the list, scrolling to the bottom until no new values appear. */
// private List<FilterOption> readAllFilterOptions() {
//     return quietly(() -> {
//         Map<String, FilterOption> found = new LinkedHashMap<>();
//         int idleRounds = 0;
//         for (int round = 0; round < 40 && idleRounds < 2; round++) {
//             int before = found.size();
//             List<WebElement> labels = driver.findElements(FILTER_OPTIONS);
//             for (WebElement label : labels) {
//                 try {
//                     FilterOption option = parseOption(label.getText());
//                     if (!option.value.isEmpty()) {
//                         found.putIfAbsent(option.value, option);
//                     }
//                 } catch (StaleElementReferenceException ignored) {
//                     // re-read on the next round
//                 }
//             }
//             idleRounds = found.size() == before ? idleRounds + 1 : 0;
//             if (!labels.isEmpty()) {
//                 try {
//                     ((JavascriptExecutor) driver).executeScript(
//                             "arguments[0].scrollIntoView({block:'end'});", labels.get(labels.size() - 1));
//                 } catch (StaleElementReferenceException ignored) {
//                     // fine
//                 }
//             }
//             pause(250);
//         }
//         return new ArrayList<>(found.values());
//     });
// }
//
// private static FilterOption parseOption(String raw) {
//     String text = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
//     Matcher m = OPTION_TEXT.matcher(text);
//     if (m.matches()) {
//         return new FilterOption(m.group(1).trim(), Integer.parseInt(m.group(2)));
//     }
//     return new FilterOption(text, -1);
// }
//
// private void waitForFilterOptionsToSettle() {
//     quietly(() -> {
//         AtomicReference<List<String>> last = new AtomicReference<>();
//         AtomicInteger stable = new AtomicInteger();
//         new WebDriverWait(driver, Duration.ofSeconds(8))
//                 .pollingEvery(Duration.ofMillis(250))
//                 .ignoring(StaleElementReferenceException.class)
//                 .until(d -> {
//                     List<String> now = new ArrayList<>();
//                     for (WebElement label : d.findElements(FILTER_OPTIONS)) {
//                         now.add(label.getText());
//                     }
//                     if (now.equals(last.get())) {
//                         stable.incrementAndGet();
//                     } else {
//                         stable.set(0);
//                         last.set(now);
//                     }
//                     return stable.get() >= 2;
//                 });
//         return null;
//     });
// }
//
// private void waitForFilterPopupToClose() {
//     quietly(() -> {
//         try {
//             new WebDriverWait(driver, Duration.ofSeconds(5))
//                     .pollingEvery(Duration.ofMillis(250))
//                     .ignoring(StaleElementReferenceException.class)
//                     .until(d -> {
//                         for (WebElement popup : d.findElements(FILTER_POPUP)) {
//                             if (popup.isDisplayed()) {
//                                 return false;
//                             }
//                         }
//                         return true;
//                     });
//         } catch (TimeoutException ignored) {
//             // carry on - the next step will report a clearer error
//         }
//         return null;
//     });
// }
//    
//   
//    
//    
//    // ==================================================================
//    // Export
//    // ==================================================================
//
//    //
//     // Clicks Export and, if a format menu appears (CSV / PDF ...), picks the
//     // requested format. If no menu appears the click is assumed to download directly.
//     
//    public ClientListPage exportAs(String format) {
//        click(exportButton);
//        String upper = format.toUpperCase();
//        By option = By.xpath("//*[(self::button or self::a or self::li or self::span or @role='menuitem') "
//                + "and contains(translate(normalize-space(.),'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'"
//                + upper + "') and string-length(normalize-space(.))<=30]");
//        WebElement item = firstDisplayed(option, 3);
//        if (item != null) {
//            safeClick(item);
//        }
//        return this;
//    }
//
//    // ==================================================================
//    // Pagination
//    // ==================================================================
//
//    // Parses "Showing 1-5 of 5" into {from, to, total}. 
//    public int[] getPaginationSummary() {
//        String text = waitUtils.waitForVisible(showingText).getText();
//        Matcher m = SHOWING.matcher(text);
//        if (!m.find()) {
//            throw new IllegalStateException("Unrecognised pagination text: '" + text + "'");
//        }
//        int from = Integer.parseInt(m.group(1));
//        int to = m.group(2) == null ? from : Integer.parseInt(m.group(2));
//        int total = Integer.parseInt(m.group(3));
//        return new int[]{from, to, total};
//    }
//
//    // Total pages from the "of N" label, or -1 if the label is not found. 
//    public int getTotalPages() {
//        WebElement el = firstDisplayed(TOTAL_PAGES_LABEL, 3);
//        if (el == null) {
//            return -1;
//        }
//        Matcher m = Pattern.compile("(\\d+)").matcher(el.getText());
//        return m.find() ? Integer.parseInt(m.group(1)) : -1;
//    }
//
//    // Value currently in the page-number box, or -1 if it can't be read. 
//    public int getCurrentPage() {
//        WebElement el = firstDisplayed(PAGE_NUMBER_INPUT, 3);
//        if (el == null) {
//            return -1;
//        }
//        try {
//            return Integer.parseInt(el.getAttribute("value").trim());
//        } catch (NumberFormatException e) {
//            return -1;
//        }
//    }
//
//    public List<Integer> getRowsPerPageOptions() {
//        List<Integer> sizes = new ArrayList<>();
//        WebElement nativeSelect = firstDisplayed(ROWS_PER_PAGE_NATIVE, 2);
//        if (nativeSelect != null) {
//            for (WebElement o : new Select(nativeSelect).getOptions()) {
//                addIfNumber(sizes, o.getText());
//            }
//            return sizes;
//        }
//        WebElement trigger = firstDisplayed(ROWS_PER_PAGE_CUSTOM, 3);
//        if (trigger == null) {
//            throw new NoSuchElementException("'Rows per page' control not found - update ROWS_PER_PAGE_* locators.");
//        }
//        safeClick(trigger);
//        By anyOption = By.xpath("//*[@role='option'] | //span[contains(@class,'flex-1 truncate')]");
//        firstDisplayed(anyOption, 3);
//        for (WebElement o : quietly(() -> driver.findElements(anyOption))) {
//            addIfNumber(sizes, o.getText());
//        }
//        trigger.sendKeys(Keys.ESCAPE);
//        return sizes;
//    }
//
//    public ClientListPage setRowsPerPage(int size) {
//        List<String> before = getRowTexts();
//        WebElement nativeSelect = firstDisplayed(ROWS_PER_PAGE_NATIVE, 2);
//        if (nativeSelect != null) {
//            new Select(nativeSelect).selectByVisibleText(String.valueOf(size));
//        } else {
//            WebElement trigger = firstDisplayed(ROWS_PER_PAGE_CUSTOM, 3);
//            if (trigger == null) {
//                throw new NoSuchElementException("'Rows per page' control not found.");
//            }
//            safeClick(trigger);
//            By option = By.xpath("//*[@role='option' and normalize-space()='" + size + "'] "
//                    + "| //span[contains(@class,'flex-1 truncate') and normalize-space()='" + size + "']");
//            safeClick(waitUtils.waitForClickable(option));
//        }
//        waitForTableChange(before);
//        return this;
//    }
//
//    public ClientListPage clickNextPage() {
//        return clickPaginationButton(3);
//    }
//
//    public ClientListPage clickPreviousPage() {
//        return clickPaginationButton(1);
//    }
//
//    public boolean isFirstPageButtonEnabled() {
//        return !isDisabled(paginationButton(0));
//    }
//
//    public boolean isPreviousPageButtonEnabled() {
//        return !isDisabled(paginationButton(1));
//    }
//
//    public boolean isNextPageButtonEnabled() {
//        return !isDisabled(paginationButton(3));
//    }
//
//    public boolean isLastPageButtonEnabled() {
//        return !isDisabled(paginationButton(4));
//    }
//
//    /
//      // Pagination bar layout (from the screenshot): « ‹ [1] › » - i.e. the five
//    //  buttons that follow the "of N" label: first, previous, page-1, next, last.
//     
//    private WebElement paginationButton(int position) {
//        List<WebElement> buttons = quietly(() -> driver.findElements(
//                By.xpath("(" + TOTAL_PAGES_LABEL_XPATH + ")[1]/following::button")));
//        if (buttons.size() <= position) {
//            throw new NoSuchElementException("Pagination button #" + position
//                    + " not found (found " + buttons.size() + ") - check TOTAL_PAGES_LABEL / pagination markup.");
//        }
//        return buttons.get(position);
//    }
//
//    private ClientListPage clickPaginationButton(int position) {
//        List<String> before = getRowTexts();
//        safeClick(paginationButton(position));
//        waitForTableChange(before);
//        return this;
//    }
//
//    private static boolean isDisabled(WebElement el) {
//        String cls = el.getAttribute("class");
//        return !el.isEnabled()
//                || "true".equals(el.getAttribute("aria-disabled"))
//                || (cls != null && (cls.contains("disabled") || cls.contains("cursor-not-allowed")));
//    }
//
//    private static void addIfNumber(List<Integer> list, String text) {
//        try {
//            int n = Integer.parseInt(text.trim());
//            if (!list.contains(n)) {
//                list.add(n);
//            }
//        } catch (NumberFormatException ignored) {
//            // not a page-size option
//        }
//    }
//
//    // ==================================================================
//    // Shared helpers
//    // ==================================================================
//
//    // After an action: wait (briefly) for the table to change, then for it to settle. 
//    private void waitForTableChange(List<String> before) {
//        quietly(() -> {
//            try {
//                new WebDriverWait(driver, Duration.ofSeconds(4))
//                        .pollingEvery(Duration.ofMillis(300))
//                        .ignoring(StaleElementReferenceException.class)
//                        .until(d -> !readRows().equals(before));
//            } catch (TimeoutException ignored) {
//                // result may legitimately equal the previous table
//            }
//            return null;
//        });
//        waitForTableToSettle();
//    }
//
//    private static void replaceText(WebElement el, String text) {
//        el.click();
//        el.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
//        if (text != null && !text.isEmpty()) {
//            el.sendKeys(text);
//        }
//    }
//
//    private void safeClick(WebElement el) {
//        try {
//            el.click();
//        } catch (ElementClickInterceptedException e) {
//            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", el);
//        }
//    }
//
//    /** First *displayed* match within the timeout, or null. Never blocks on the implicit wait. */
//    private WebElement firstDisplayed(By locator, int seconds) {
//        return quietly(() -> {
//            try {
//                return new WebDriverWait(driver, Duration.ofSeconds(seconds))
//                        .pollingEvery(Duration.ofMillis(250))
//                        .ignoring(StaleElementReferenceException.class)
//                        .until(d -> {
//                            List<WebElement> found = d.findElements(locator);
//                            for (int i = found.size() - 1; i >= 0; i--) {
//                                if (found.get(i).isDisplayed()) {
//                                    return found.get(i);
//                                }
//                            }
//                            return null;
//                        });
//            } catch (TimeoutException e) {
//                return null;
//            }
//        });
//    }
//
//    /**
//     * Runs an action with the implicit wait switched off. Config sets a 20s implicit
//     * wait, which would make every "is this element absent?" check (e.g. zero rows
//     * after a negative search) stall for 20s.
//     */
//    private <T> T quietly(Supplier<T> action) {
//        if (quietDepth++ == 0) {
//            driver.manage().timeouts().implicitlyWait(Duration.ZERO);
//        }
//        try {
//            return action.get();
//        } finally {
//            if (--quietDepth == 0) {
//                driver.manage().timeouts().implicitlyWait(
//                        Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
//            }
//        }
//    }
//
//    private static void pause(long millis) {
//        try {
//            Thread.sleep(millis);
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//        }
//    }
//}
//
//
//







package com.routeye.framework.pages.client;

import com.routeye.framework.pages.common.BaseListPage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/**
 * Settings -> Clients list page. Table reading, search, sort, filter, export and
 * pagination all come from BaseListPage; only what is specific to Clients lives here.
 */
public class ClientListPage extends BaseListPage {

    private final By clientsTab = By.cssSelector("div[role='tab'][data-tab-label='Clients']");
    private final By addButton = By.xpath("//button[normalize-space()='+ Add']");

    public ClientListPage(WebDriver driver) {
        super(driver);
    }

    public ClientListPage goToClientsTab() {
        click(clientsTab);
        return this;
    }

    public AddClientPage clickAdd() {
        click(addButton);
        return new AddClientPage(driver);
    }

    /** Kept so existing tests keep compiling - same as search(text). */
    public ClientListPage searchClient(String text) {
        search(text);
        return this;
    }

    /** Returns true if a client with this exact name appears in the list. */
    public boolean isClientPresent(String clientName) {
        By clientRow = By.xpath("//*[normalize-space(text())='" + clientName + "']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.visibilityOfElementLocated(clientRow));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
