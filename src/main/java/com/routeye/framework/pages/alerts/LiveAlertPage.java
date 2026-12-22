package com.routeye.framework.pages.alerts;

import com.routeye.framework.config.ConfigReader;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sidebar -> ALERTS -> Live Alert: the alert type tabs (Lock 24, Unlock 31 ...), the list, its
 * "Showing 1-24 of 24" footer, and Export.
 *
 * Also: the Total / Non-critical / Critical counters, "Search for alert", and the filter panel
 * (Apply Filters -> Select Sub-Account -> Select Asset).
 *
 * Opens the page by clicking the ALERTS module (falling back to the /alerts/live address) and
 * closes the global alerts drawer on the right. Clicks scroll the target into view and retry, and
 * every wait time has a default, so a missing config key cannot stop the test before it starts.
 */
public class LiveAlertPage {

    private static final Pattern TAB = Pattern.compile("^([A-Za-z][A-Za-z \\-]*?)\\s*(\\d+)$");
    // "Showing 1-24 of 24": the dash may be a hyphen or a longer dash, the spaces may be non-breaking
    private static final Pattern FOOTER =
            Pattern.compile("Showing\\s+\\d+\\s*[\\-\\u2010-\\u2015\\u2212]\\s*\\d+\\s+of\\s+(\\d+)");
    private static final Pattern FOOTER_FULL =
            Pattern.compile("Showing\\s+(\\d+)\\s*[\\-\\u2010-\\u2015\\u2212]\\s*(\\d+)\\s+of\\s+(\\d+)");
    private static final Set<String> NOT_TABS = Set.of("ALL", "LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final By clickable = By.cssSelector("button, [role='tab'], [role='button']");
    private final By rows = By.cssSelector("table tbody tr");
    private final By headers = By.cssSelector("table th");
    private final By passwordField = By.cssSelector("input[type='password']");
    private final By exportButton = By.xpath("//button[contains(normalize-space(.),'Export')]");
    private final By alertsModule = By.xpath("//span[normalize-space()='ALERTS']");
    private final By closeDrawer = By.cssSelector("button[aria-label='Close drawer']");

    private final WebDriver driver;
    private final WebDriverWait wait;
    private final WebDriverWait openWait;

    public LiveAlertPage(WebDriver driver) {
        this.driver = driver;
        int seconds = seconds("explicit.wait", 15);
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(seconds));
        this.wait.ignoring(StaleElementReferenceException.class);
        // opening the page can be slower than a normal click
        this.openWait = new WebDriverWait(driver, Duration.ofSeconds(Math.max(seconds, 30)));
        this.openWait.ignoring(StaleElementReferenceException.class);
    }

    // ------------------------------------------------------------------ open

    public void open() {
        // Let the login finish before leaving the login page
        try {
            openWait.until(d -> findNow(passwordField).isEmpty());
        } catch (TimeoutException e) {
            throw new AssertionError("Login did not finish. URL=" + driver.getCurrentUrl()
                    + " | Check test.username and test.password", e);
        }

        long started = System.nanoTime();
        if (!isReady()) {
            // After login the app opens Monitoring (a heavy page with the map). Going straight to the Live Alert
            // URL skips that load completely. Set alerts.open.direct=false to click the ALERTS module instead.
            if ("true".equalsIgnoreCase(ConfigReader.get("alerts.open.direct", "true"))
                    && !driver.getCurrentUrl().contains("/alerts")) {
                driver.get(ConfigReader.get("base.url") + "/alerts/live");
                waitReady(25);
            }
            if (!isReady() && !driver.getCurrentUrl().contains("/alerts")) {
                waitFor(40, () -> firstDisplayed(alertsModule) != null);
                if (!clickAlertsModule()) {
                    driver.get(ConfigReader.get("base.url") + "/alerts/live");
                }
            }
            if (!waitReady(8)) {
                System.out.println("[live alert] open: not ready yet at " + driver.getCurrentUrl()
                        + " (tabs=" + getTabs() + ", footer=" + footerTotal() + ") - trying the Live Alert tab");
                // the module may have opened another sub-tab (Alert Configuration / Template Repository)
                clickIfPresent(By.xpath("//button[contains(normalize-space(.),'Live Alert')]"));
            }
            if (!waitReady(4)) {
                System.out.println("[live alert] open: still not ready - reloading " + "/alerts/live");
                driver.get(ConfigReader.get("base.url") + "/alerts/live");
            }
        }

        closeGlobalAlertDrawer();
        System.out.printf("[live alert] open: reached the Live Alert page in %.1fs%n", (System.nanoTime() - started) / 1e9);

        if (!waitReady(30)) {
            throw new AssertionError("Live Alert not ready. URL=" + driver.getCurrentUrl()
                    + " | tabs=" + getTabs()
                    + " | footer=" + footerTotal()
                    + " | tables=" + findNow(By.tagName("table")).size()
                    + " | clickable=" + findNow(clickable).size());
        }
    }

    /** Loads the Live Alert page afresh (clears search and filters held on the screen). */
    public void reload() {
        driver.get(ConfigReader.get("base.url") + "/alerts/live");
        if (!waitReady(25)) {
            throw new AssertionError("Live Alert did not load after reload. URL=" + driver.getCurrentUrl());
        }
        closeGlobalAlertDrawer();
    }

    /** Closes the global alerts drawer (the arrow on the right) if it is open. */
    public void closeGlobalAlertDrawer() {
        ((JavascriptExecutor) driver).executeScript(
                "var b = document.querySelector(\"button[aria-label='Close drawer']\");"
                        + "if (b && b.offsetParent !== null) { b.click(); }");
    }

    /**
     * Clicks one of the three cards (Total / Non-critical / Critical Alerts) and waits a moment for the
     * list to follow. Returns false if the card was not found.
     */
    public boolean openCard(String cardLabel) {
        Object clicked = ((JavascriptExecutor) driver).executeScript(
                "var label = arguments[0];"
                        + "var span = Array.from(document.querySelectorAll('span')).find(function(s){"
                        + "return s.textContent.trim() === label && s.offsetParent !== null;});"
                        + "if (!span) return false;"
                        + "var el = span;"
                        + "for (var i = 0; i < 4 && el; i++, el = el.parentElement) {"
                        + "if (getComputedStyle(el).cursor === 'pointer') { el.click(); return true; }}"
                        + "span.click(); return true;", cardLabel);
        pause(1500);
        return Boolean.TRUE.equals(clicked);
    }

    /** {rows drawn, rows saying non-critical, rows saying critical (and not non-critical)}. */
    public int[] renderedSeverityRows() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var all = 0, non = 0, crit = 0;"
                        + "Array.from(document.querySelectorAll('tbody tr')).forEach(function(r){"
                        + "var t = (r.innerText || '').toLowerCase(); if (!t.trim()) return; all++;"
                        + "if (t.indexOf('non-critical') >= 0) non++; else if (t.indexOf('critical') >= 0) crit++;});"
                        + "return [all, non, crit];");
        List<?> v = (List<?>) raw;
        return new int[]{((Number) v.get(0)).intValue(), ((Number) v.get(1)).intValue(), ((Number) v.get(2)).intValue()};
    }

    /** Fast check (one browser call): the Live Alert page is showing its counters, tabs and footer. */
    private boolean isReady() {
        Object ready = ((JavascriptExecutor) driver).executeScript(
                "var t = document.body ? document.body.innerText : '';"
                        + "return /Total Alerts/.test(t) && /Showing\\s+\\d+/.test(t);");
        return Boolean.TRUE.equals(ready) && !getTabs().isEmpty();
    }

    private boolean waitReady(int seconds) {
        try {
            new WebDriverWait(driver, Duration.ofSeconds(seconds))
                    .ignoring(StaleElementReferenceException.class)
                    .until(d -> isReady());
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    private boolean clickAlertsModule() {
        return clickIfPresent(alertsModule);
    }

    /** Clicks the first visible match (scrolling to it first). Returns false if there is none. */
    private boolean clickIfPresent(By by) {
        for (WebElement element : findNow(by)) {
            try {
                if (element.isDisplayed()) {
                    click(element);
                    return true;
                }
            } catch (StaleElementReferenceException e) {
                // re-rendered - try the next one
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ tabs and counts

    /** Tab name -> count, read from the screen (one browser call). */
    public Map<String, Integer> getTabs() {
        Map<String, Integer> tabs = new LinkedHashMap<>();
        for (String[] tab : readTabs()) {
            String name = tab[0];
            if (!NOT_TABS.contains(name.toUpperCase()) && !name.contains("Alerts")) {
                tabs.putIfAbsent(name, Integer.parseInt(tab[1]));
            }
        }
        return tabs;
    }

    /** {name, count} of every visible button that reads like "Unlock 31". */
    private List<String[]> readTabs() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var out = [];"
                        + "Array.from(document.querySelectorAll(\"button,[role='tab'],[role='button']\")).forEach(function(b){"
                        + "if (b.offsetParent === null) return;"
                        + "var t = (b.innerText || '').replace(/\\s+/g, ' ').trim();"
                        + "var m = t.match(/^([A-Za-z][A-Za-z \\-]*?)\\s*(\\d+)$/);"
                        + "if (m) out.push([m[1].trim(), m[2]]);});"
                        + "return out;");
        List<String[]> tabs = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                List<?> pair = (List<?>) item;
                tabs.add(new String[]{String.valueOf(pair.get(0)), String.valueOf(pair.get(1))});
            }
        }
        return tabs;
    }

    public int getTotalAlerts() {
        Matcher m = Pattern.compile("Total Alerts\\s*(\\d+)").matcher(pageText());
        if (m.find()) return Integer.parseInt(m.group(1));
        throw new org.openqa.selenium.NoSuchElementException("Total Alerts count not found");
    }

    public void openTab(String name, int expected) {
        Object clicked = ((JavascriptExecutor) driver).executeScript(
                "var want = arguments[0]; var found = null;"
                        + "Array.from(document.querySelectorAll(\"button,[role='tab'],[role='button']\")).forEach(function(b){"
                        + "if (found || b.offsetParent === null) return;"
                        + "var t = (b.innerText || '').replace(/\\s+/g, ' ').trim();"
                        + "var m = t.match(/^([A-Za-z][A-Za-z \\-]*?)\\s*(\\d+)$/);"
                        + "if (m && m[1].trim() === want) found = b;});"
                        + "if (!found) return false;"
                        + "found.scrollIntoView({block:'center'}); found.click(); return true;", name);
        if (!Boolean.TRUE.equals(clicked)) {
            throw new AssertionError("Tab '" + name + "' was not found | tabs=" + getTabs());
        }
        try {
            wait.until(d -> {
                List<String> types = alertTypesOnPage();
                return !types.isEmpty() && types.get(0).equalsIgnoreCase(name);
            });
        } catch (TimeoutException e) {
            throw new AssertionError("Table did not show '" + name + "' rows (tab count "
                    + expected + ") | first rows=" + alertTypesOnPage(), e);
        }
    }

    public int footerTotal() {
        Matcher m = FOOTER.matcher(pageText());
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** The footer text as shown, e.g. "Showing 1-10 of 11" (for messages). */
    public String footerText() {
        String text = pageText();
        int at = text.indexOf("Showing");
        return at < 0 ? "(no 'Showing' text on the page)" : text.substring(at, Math.min(text.length(), at + 30));
    }

    /** Clicks a tab by name without waiting for its rows (the list may be empty). False if not found. */
    public boolean selectTab(String name) {
        Object clicked = ((JavascriptExecutor) driver).executeScript(
                "var want = arguments[0]; var found = null;"
                        + "Array.from(document.querySelectorAll(\"button,[role='tab'],[role='button']\")).forEach(function(b){"
                        + "if (found || b.offsetParent === null) return;"
                        + "var t = (b.innerText || '').replace(/\\s+/g, ' ').trim();"
                        + "var m = t.match(/^([A-Za-z][A-Za-z \\-]*?)\\s*(\\d+)$/);"
                        + "if (m && m[1].trim() === want) found = b;});"
                        + "if (!found) return false;"
                        + "found.scrollIntoView({block:'center'}); found.click(); return true;", name);
        pause(1000);
        return Boolean.TRUE.equals(clicked);
    }

    /** {from, to, total} from the footer "Showing 1-24 of 24", or null if it is not showing. */
    public int[] footerSummary() {
        Matcher m = FOOTER_FULL.matcher(pageText());
        return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                Integer.parseInt(m.group(3))} : null;
    }

    /**
     * Alert Type of every row, across all pages.
     *
     * The list scrolls inside its own box and may only draw the rows that are in view, so each page is
     * read while scrolling down until the number of rows in the footer's range ("Showing 1-24") has been
     * seen. The next page is opened only if the footer says there are more rows after this page.
     */
    public List<String> allAlertTypes() {
        List<String> all = new ArrayList<>();
        int pageNumber = 1;
        for (int guard = 0; guard < 100; guard++) {
            all.addAll(typesOnCurrentPage());
            int[] summary = footerSummary();
            if (summary == null || summary[1] >= summary[2]) {
                break;
            }
            pageNumber++;
            List<WebElement> next = findNow(By.xpath("//button[normalize-space()='" + pageNumber + "']"));
            if (next.isEmpty()) {
                System.out.println("[live alert] footer says " + summary[1] + " of " + summary[2]
                        + " but there is no page " + pageNumber + " button - stopping");
                break;
            }
            String before = firstRowText();
            click(next.get(0));
            try {
                wait.until(d -> !firstRowText().equals(before));
            } catch (TimeoutException e) {
                break;
            }
        }
        return all;
    }

    /** Reads the rows of the current page, scrolling the list down until all rows in the footer's range were seen. */
    private List<String> typesOnCurrentPage() {
        int[] summary = footerSummary();
        int wanted = summary == null ? Integer.MAX_VALUE : summary[1] - summary[0] + 1;
        Map<String, String> byRow = new LinkedHashMap<>(); // whole row text -> alert type
        scrollList("top");
        for (int step = 0; step < 60; step++) {
            for (String[] row : readRows()) {
                byRow.putIfAbsent(row[0], row[1]);
            }
            if (byRow.size() >= wanted || !scrollList("down")) {
                break;
            }
            pause(250);
        }
        scrollList("top");
        System.out.println("[live alert] rows read on this page: " + byRow.size()
                + (wanted == Integer.MAX_VALUE ? "" : " (footer range says " + wanted + ")"));
        return new ArrayList<>(byRow.values());
    }

    /** {whole row text, alert type} for every row of the list that is on the page right now. */
    /**
     * The values under one column heading (for example "Device IMEI") of the page that is showing, read
     * while scrolling the list so rows outside the box are included. Repeats are removed.
     */
    public List<String> getColumnValues(String column) {
        int[] summary = footerSummary();
        int wanted = summary == null ? Integer.MAX_VALUE : summary[1] - summary[0] + 1;
        Set<String> rowsSeen = new LinkedHashSet<>();
        Set<String> values = new LinkedHashSet<>();
        scrollList("top");
        for (int step = 0; step < 60; step++) {
            for (String[] row : readRows(column)) {
                rowsSeen.add(row[0]);
                if (!row[1].isEmpty()) values.add(row[1]);
            }
            if (rowsSeen.size() >= wanted || !scrollList("down")) {
                break;
            }
            pause(250);
        }
        scrollList("top");
        return new ArrayList<>(values);
    }

    private List<String[]> readRows() {
        return readRows("ALERT TYPE");
    }

    /** {whole row text, text of the cell under the given column heading} for every row drawn now. */
    private List<String[]> readRows(String column) {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var want = arguments[0];"
                        + "var th = Array.from(document.querySelectorAll('th,[role=\"columnheader\"]')).find(function(h){"
                        + "return h.textContent.trim().toUpperCase() === want;});"
                        + "if (!th) return [];"
                        + "var idx = Array.from(th.parentElement.children).indexOf(th);"
                        + "var rows = Array.from(document.querySelectorAll('tbody tr, [role=\"row\"]')).filter(function(r){"
                        + "return !r.querySelector('th,[role=\"columnheader\"]') && r.children.length > idx;});"
                        + "return rows.map(function(r){return [r.textContent.replace(/\\s+/g,' ').trim(),"
                        + "r.children[idx].textContent.replace(/\\s+/g,' ').trim()];});", column.toUpperCase());
        List<String[]> rows = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                List<?> pair = (List<?>) item;
                rows.add(new String[]{String.valueOf(pair.get(0)), String.valueOf(pair.get(1))});
            }
        }
        return rows;
    }

    /** Scrolls the box the list sits in: "down" by most of its height, or "top". Returns true if it moved. */
    private boolean scrollList(String direction) {
        Object moved = ((JavascriptExecutor) driver).executeScript(
                "var r = document.querySelector('table tbody tr'); if (!r) return false;"
                        + "var el = r.parentElement;"
                        + "while (el && el !== document.body) {"
                        + "var cs = getComputedStyle(el);"
                        + "if ((cs.overflowY === 'auto' || cs.overflowY === 'scroll') && el.scrollHeight > el.clientHeight + 2) {"
                        + "var before = el.scrollTop;"
                        + "el.scrollTop = arguments[0] === 'top' ? 0 : before + Math.max(el.clientHeight * 0.8, 50);"
                        + "return el.scrollTop !== before;}"
                        + "el = el.parentElement;}"
                        + "return false;", direction);
        return Boolean.TRUE.equals(moved);
    }

    private String firstRowText() {
        List<WebElement> found = findNow(rows);
        try {
            return found.isEmpty() ? "" : found.get(0).getText();
        } catch (StaleElementReferenceException e) {
            return "";
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ export

    /**
     * Assumes Export shows a menu with format names such as CSV or Excel. The menu is redrawn when it
     * opens, so if the option goes stale before it is clicked, the whole Export -> format click is repeated.
     */
    public void export(String format) {
        By option = By.xpath("//*[contains(translate(normalize-space(text()),"
                + "'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ'),'" + format.toUpperCase() + "')]");
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                click(wait.until(d -> firstDisplayed(exportButton)));
                click(wait.until(d -> firstDisplayed(option)));
                return;
            } catch (StaleElementReferenceException e) {
                if (attempt == 3) {
                    throw e;
                }
                pause(500);
            }
        }
    }

    /**
     * findElements without the driver's implicit wait. "Is it there?" questions (is the drawer open? is the
     * login field gone?) must answer at once; with the implicit wait on, every "no" costs the full wait.
     */
    private List<WebElement> findNow(By by) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            return driver.findElements(by);
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
        }
    }

    private WebElement firstDisplayed(By by) {
        for (WebElement element : findNow(by)) {
            try {
                if (element.isDisplayed()) {
                    return element;
                }
            } catch (StaleElementReferenceException e) {
                // re-rendered - skip
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ rows

    private List<String> alertTypesOnPage() {
        int column = -1;
        List<WebElement> heads = findNow(headers);
        for (int i = 0; i < heads.size(); i++) {
            if (clean(heads.get(i).getAttribute("textContent")).equalsIgnoreCase("Alert Type")) {
                column = i;
            }
        }
        List<String> types = new ArrayList<>();
        if (column < 0) return types;
        for (WebElement row : findNow(rows)) {
            List<WebElement> cells = row.findElements(By.tagName("td"));
            if (cells.size() > column) {
                types.add(clean(cells.get(column).getAttribute("textContent")));
            }
        }
        return types;
    }

    // ------------------------------------------------------------------ counters

    public static final String TOTAL = "Total Alerts";
    public static final String NON_CRITICAL = "Non-critical Alerts";
    public static final String CRITICAL = "Critical Alerts";

    /** The number on a counter card ("Total Alerts", "Non-critical Alerts", "Critical Alerts"), or null if none shows. */
    public Integer count(String cardLabel) {
        Object value = ((JavascriptExecutor) driver).executeScript(
                "var label = arguments[0];"
                        + "var span = Array.from(document.querySelectorAll('span')).find(function(s){"
                        + "return s.textContent.trim() === label && s.offsetParent !== null;});"
                        + "if (!span) return null;"
                        + "var el = span.parentElement;"
                        + "for (var i = 0; i < 5 && el; i++, el = el.parentElement) {"
                        + "var m = el.textContent.replace(label, '').match(/\\d[\\d,]*/);"
                        + "if (m) return parseInt(m[0].replace(/,/g, ''), 10);}"
                        + "return null;", cardLabel);
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    // ------------------------------------------------------------------ search

    private static final Pattern IMEI = Pattern.compile("\\b\\d{12,15}\\b");

    /** The first IMEI-looking number (12-15 digits) on the page, or the fallback if none is showing. */
    public String anyAvailableImei(String fallback) {
        Matcher matcher = IMEI.matcher(driver.findElement(By.tagName("body")).getText());
        return matcher.find() ? matcher.group() : fallback;
    }

    /** Types into "Search for alert" (empty text clears it). */
    public void search(String text) {
        System.out.println("[live alert] search: " + (text.isEmpty() ? "(clear)" : text));
        WebElement box = waitDisplayed(By.cssSelector("input[placeholder='Search for alert']"), "Search for alert box");
        ((JavascriptExecutor) driver).executeScript("arguments[0].focus();", box);
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(text.isEmpty() ? Keys.BACK_SPACE : text);
    }

    /** True once the page text shows this text (includes rows hidden by the table's scroll box). */
    public boolean waitUntilPageShows(String text, int seconds) {
        return waitFor(seconds, () -> Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
                "return document.body.innerText.indexOf(arguments[0]) >= 0;", text)));
    }

    /** The text of the first rows of the alert table, for messages. */
    public String sampleRows() {
        Object rows = ((JavascriptExecutor) driver).executeScript(
                "return Array.from(document.querySelectorAll(\"tbody tr,[role='row']\")).slice(0, 4)"
                        + ".map(function(r){return (r.innerText||'').replace(/\\s+/g,' ').trim();}).join(' || ');");
        return String.valueOf(rows);
    }

    public boolean waitUntilFooterShowsAny(Set<Integer> totals, int seconds) {
        return waitFor(seconds, () -> totals.contains(footerTotal()));
    }

    public boolean waitUntilFooterTotalIs(int total, int seconds) {
        return waitFor(seconds, () -> footerTotal() == total);
    }

    // ------------------------------------------------------------------ rows per page and pages

    private final By rowsPerPageSelect = By.xpath("//span[contains(normalize-space(),'Rows per page')]/following::select[1]");

    /**
     * Chooses 10, 25, 50, 100 or all in "Rows per page" the way a person does: opens the dropdown, then
     * clicks the option. (If the click on the option is refused, the value is set directly instead.)
     */
    public void setRowsPerPage(String value) {
        WebElement dropdown = waitDisplayed(rowsPerPageSelect, "Rows per page dropdown");
        System.out.println("[live alert] click: Rows per page dropdown, choose '" + value + "'");
        click(dropdown);          // opens the list
        pause(700);               // so the open list can be seen
        try {
            dropdown.findElement(By.cssSelector("option[value='" + value + "']")).click();
        } catch (RuntimeException e) {
            new org.openqa.selenium.support.ui.Select(dropdown).selectByValue(value);
        }
        if (!value.equals(rowsPerPage())) {
            new org.openqa.selenium.support.ui.Select(waitDisplayed(rowsPerPageSelect, "Rows per page dropdown"))
                    .selectByValue(value);
        }
        pause(1200);
    }

    /** The value now chosen in "Rows per page". */
    public String rowsPerPage() {
        return new org.openqa.selenium.support.ui.Select(waitDisplayed(rowsPerPageSelect, "Rows per page dropdown"))
                .getFirstSelectedOption().getAttribute("value");
    }

    private WebElement pageButton(String titlePart) {
        return firstDisplayed(By.xpath("//button[contains(@title,'" + titlePart + "')]"));
    }

    public boolean hasPageButton(String titlePart) {
        return pageButton(titlePart) != null;
    }

    /** True if the "Next page" / "Previous page" button exists and is not disabled. */
    public boolean isPageButtonEnabled(String titlePart) {
        WebElement button = pageButton(titlePart);
        return button != null && button.isEnabled() && button.getAttribute("disabled") == null;
    }

    /** Clicks "Next page" (titlePart "Next page") or "Previous page" (titlePart "Prev"). False if it cannot be clicked. */
    public boolean clickPageButton(String titlePart) {
        if (!isPageButtonEnabled(titlePart)) {
            return false;
        }
        click(pageButton(titlePart));
        pause(1000);
        return true;
    }

    // ------------------------------------------------------------------ columns panel

    private final By columnsButton = By.xpath("//button[.//span[normalize-space()='Columns']]");
    private final By columnSearch = By.cssSelector("input[placeholder='Search for columns']");

    public void openColumns() {
        if (!columnsPanelOpen()) {
            click(waitDisplayed(columnsButton, "Columns button"));
        }
        if (!waitFor(5, this::columnsPanelOpen)) {
            throw new AssertionError("The Columns panel did not open (no 'Search for columns' box)");
        }
    }

    public boolean columnsPanelOpen() {
        return firstDisplayed(columnSearch) != null;
    }

    /** Closes the Columns panel with its X (cross) button. */
    public void closeColumns() {
        if (!columnsPanelOpen()) {
            return;
        }
        By cross = By.xpath("//input[@placeholder='Search for columns']"
                + "/ancestor::div[.//button[.//*[contains(@class,'lucide-x')]]][1]"
                + "//button[.//*[contains(@class,'lucide-x')]]");
        WebElement button = firstDisplayed(cross);
        if (button != null) {
            System.out.println("[live alert] click: X (close the Columns panel)");
            click(button);
            pause(500);
        }
        if (columnsPanelOpen()) {
            click(waitDisplayed(columnsButton, "Columns button"));   // the Columns button toggles it
            pause(500);
        }
        if (columnsPanelOpen()) {
            new org.openqa.selenium.interactions.Actions(driver).sendKeys(Keys.ESCAPE).perform();
            pause(500);
        }
    }

    /** Clicks Show All, Hide All or Reset inside the Columns panel. */
    public void columnsAction(String name) {
        System.out.println("[live alert] columns: " + name);
        click(waitDisplayed(By.xpath("//button[normalize-space()='" + name + "']"), "Columns '" + name + "' button"));
        pause(800);
    }

    public void searchColumns(String text) {
        WebElement box = waitDisplayed(columnSearch, "Search for columns box");
        ((JavascriptExecutor) driver).executeScript("arguments[0].focus();", box);
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(text.isEmpty() ? Keys.BACK_SPACE : text);
        pause(600);
    }

    /** The columns listed in the panel: {name, "true" if ticked}. */
    public List<String[]> columnChoices() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var input = document.querySelector(\"input[placeholder='Search for columns']\");"
                        + "if (!input) return [];"
                        + "var box = input;"
                        + "for (var i = 0; i < 8 && box.parentElement; i++) {"
                        + "box = box.parentElement;"
                        + "if (box.querySelectorAll(\"input[type='checkbox']\").length > 0) break;}"
                        + "return Array.from(box.querySelectorAll(\"input[type='checkbox']\"))"
                        + ".filter(function(c){return c.offsetParent !== null;})"
                        + ".map(function(c){var l = c.closest('label') || c.parentElement;"
                        + "return [(l.innerText || l.textContent || '').replace(/\\s+/g, ' ').trim(),"
                        + "c.checked ? 'true' : 'false'];});");
        List<String[]> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                List<?> pair = (List<?>) item;
                out.add(new String[]{String.valueOf(pair.get(0)), String.valueOf(pair.get(1))});
            }
        }
        return out;
    }

    /** Ticks or unticks the named column in the panel. False if there is no such column. */
    public boolean setColumn(String name, boolean on) {
        Object done = ((JavascriptExecutor) driver).executeScript(
                "var want = arguments[0], on = arguments[1];"
                        + "var input = document.querySelector(\"input[placeholder='Search for columns']\");"
                        + "var box = input;"
                        + "for (var i = 0; i < 8 && box && box.parentElement; i++) {"
                        + "box = box.parentElement;"
                        + "if (box.querySelectorAll(\"input[type='checkbox']\").length > 0) break;}"
                        + "var found = false;"
                        + "Array.from(box.querySelectorAll(\"input[type='checkbox']\")).forEach(function(c){"
                        + "var l = c.closest('label') || c.parentElement;"
                        + "var t = (l.innerText || l.textContent || '').replace(/\\s+/g, ' ').trim();"
                        + "if (!found && t === want) { found = true; if (c.checked !== on) { c.click(); } }});"
                        + "return found;", name, on);
        pause(600);
        return Boolean.TRUE.equals(done);
    }

    /** The column headings of the table that are showing now. */
    public List<String> columnHeaders() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "return Array.from(document.querySelectorAll('table th')).map(function(h){"
                        + "return (h.textContent || '').replace(/\\s+/g, ' ').trim();})"
                        + ".filter(function(t){return t.length > 0;});");
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) out.add(String.valueOf(o));
        }
        return out;
    }

    // ------------------------------------------------------------------ the table's first row

    /** Heading -> text of the first row of the table (a value to search for in each field). */
    public Map<String, String> firstRowFields() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var heads = Array.from(document.querySelectorAll('table th')).map(function(h){"
                        + "return (h.textContent || '').replace(/\\s+/g, ' ').trim();});"
                        + "var row = document.querySelector('tbody tr'); if (!row) return [];"
                        + "return Array.from(row.querySelectorAll('td')).map(function(c, i){"
                        + "return [heads[i] || ('column ' + (i + 1)), (c.innerText || '').replace(/\\s+/g, ' ').trim()];});");
        Map<String, String> out = new LinkedHashMap<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                List<?> pair = (List<?>) item;
                out.putIfAbsent(String.valueOf(pair.get(0)), String.valueOf(pair.get(1)));
            }
        }
        return out;
    }

    /** How many drawn rows do NOT contain the text (ignoring case and spacing). */
    public int renderedRowsWithout(String text) {
        Object count = ((JavascriptExecutor) driver).executeScript(
                "var want = arguments[0].toLowerCase().replace(/\\s+/g, ' '); var n = 0;"
                        + "Array.from(document.querySelectorAll('tbody tr')).forEach(function(r){"
                        + "var t = (r.innerText || '').toLowerCase().replace(/\\s+/g, ' '); if (!t.trim()) return;"
                        + "if (t.indexOf(want) < 0) n++;});"
                        + "return n;", text);
        return count instanceof Number ? ((Number) count).intValue() : -1;
    }

    // ------------------------------------------------------------------ filter panel

    private final By applyFiltersButton = By.xpath("//button[contains(normalize-space(.),'Apply Filters')]");
    private final By optionSearch = By.xpath("//input[@placeholder='Search options...']");

    /** Clicks "Apply Filters" at the top, which opens the filter panel, and waits for Select Sub-Account. */
    public void openFilterPanel() {
        System.out.println("[live alert] click: Apply Filters (opens the filter panel)");
        click(waitDisplayed(applyFiltersButton, "Apply Filters button"));
        if (!waitFor(10, () -> firstDisplayed(By.xpath(leaf("select sub-account"))) != null)) {
            throw new AssertionError("The filter panel did not open: no 'Select Sub-Account' showing after Apply Filters");
        }
    }

    /**
     * Select Sub-Account: all sub-accounts start selected, so click "All" to untick everything,
     * search for the name and tick it. Then moves on by clicking the "Select Asset" label (which also
     * closes the dropdown).
     */
    public void selectOnlySubAccount(String name) {
        openSubAccountDropdownAndUntickAll();
        WebElement box = waitDisplayed(optionSearch, "Search options box");
        ((JavascriptExecutor) driver).executeScript("arguments[0].focus();", box);
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(name);
        System.out.println("[live alert] type: " + name);
        tickSubAccount(name);
    }

    /**
     * Same, but picks the sub-account that is number {@code index} (0 = first) in the list instead of
     * searching for a name. Returns its name, or null if the list has no such entry.
     */
    public String selectSubAccountByIndex(int index) {
        openSubAccountDropdownAndUntickAll();
        List<String> names = openDropdownOptions();
        names.removeIf(n -> n.equalsIgnoreCase("All"));
        if (index >= names.size()) {
            return null;
        }
        String name = names.get(index);
        tickSubAccount(name);
        return name;
    }

    private void openSubAccountDropdownAndUntickAll() {
        By byLabel = By.xpath("(" + leaf("select sub-account") + ")[1]"
                + "/following::div[contains(@class,'overflow-hidden')][1]");
        By byChips = By.xpath("//span[contains(normalize-space(),'more')]"
                + "/ancestor::div[contains(@class,'overflow-hidden')][1]");
        System.out.println("[live alert] click: Select Sub-Account dropdown");
        click(waitDisplayed(firstDisplayed(byLabel) != null ? byLabel : byChips, "Select Sub-Account dropdown"));

        System.out.println("[live alert] click: option 'All' (untick all sub-accounts)");
        click(waitDisplayed(optionSpan("All"), "option 'All'"));
        pause(300);
    }

    private void tickSubAccount(String name) {
        System.out.println("[live alert] click: sub-account option '" + name + "'");
        click(waitDisplayed(By.xpath("//span[contains(@class,'truncate')][normalize-space()='" + name + "']"),
                "sub-account option '" + name + "'"));
        pause(300);
    }

    /**
     * The options of the dropdown that is open now: the entries (span "flex-1 truncate") in the same box as
     * its "Search options..." field. Other fields of the filter panel are not included.
     */
    private List<String> openDropdownOptions() {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "var input = document.querySelector(\"input[placeholder='Search options...']\");"
                        + "if (!input) return [];"
                        + "var box = input;"
                        + "for (var i = 0; i < 8 && box.parentElement; i++) {"
                        + "box = box.parentElement;"
                        + "if (box.querySelectorAll('span.flex-1.truncate').length > 0) break;}"
                        + "return Array.from(box.querySelectorAll('span.flex-1.truncate'))"
                        + ".filter(function(e){return e.offsetParent !== null;})"
                        + ".map(function(e){return (e.innerText || '').trim();})"
                        + ".filter(function(t){return t.length > 0;});");
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                if (!out.contains(String.valueOf(o))) out.add(String.valueOf(o));
            }
        }
        return out;
    }

    /** Texts of the visible elements matching a CSS selector (no empty ones, no repeats). */
    private List<String> visibleTexts(String css) {
        Object raw = ((JavascriptExecutor) driver).executeScript(
                "return Array.from(document.querySelectorAll(arguments[0])).filter(function(e){"
                        + "return e.offsetParent !== null;}).map(function(e){return (e.innerText||'').trim();})"
                        + ".filter(function(t){return t.length > 0;});", css);
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                if (!out.contains(String.valueOf(o))) out.add(String.valueOf(o));
            }
        }
        return out;
    }

    /**
     * Select Asset: opens the dropdown behind the "Select Asset" label and picks the first asset
     * (skipping "All"). Returns the name that was picked.
     */
    public String selectFirstAsset() {
        String asset = selectAssetByIndex(0);
        if (asset == null) {
            throw new AssertionError("No asset options were listed under 'Select Asset'");
        }
        return asset;
    }

    /** Picks the asset that is number {@code index} (0 = first, "All" skipped). Null if there is none. */
    public String selectAssetByIndex(int index) {
        System.out.println("[live alert] click: 'Select Asset' label");
        click(waitDisplayed(By.xpath("//label[normalize-space()='Select Asset']"), "'Select Asset' label"));
        // The label points at its control through for="..."; click that control to open the list
        By control = By.xpath("//*[@id=//label[normalize-space()='Select Asset']/@for]");
        if (firstDisplayed(control) != null) {
            click(firstDisplayed(control));
        }
        By options = By.xpath("//span[contains(@class,'flex-1')][contains(@class,'truncate')]");
        waitFor(10, () -> !findNow(options).isEmpty());
        int seen = 0;
        for (WebElement option : findNow(options)) {
            try {
                String text = option.getText().trim();
                if (option.isDisplayed() && !text.isEmpty() && !text.equalsIgnoreCase("All")) {
                    if (seen++ == index) {
                        System.out.println("[live alert] click: asset '" + text + "'");
                        click(option);
                        pause(300);
                        return text;
                    }
                }
            } catch (StaleElementReferenceException e) {
                // re-rendered - try the next one
            }
        }
        return null;
    }

    /**
     * After choosing the sub-account and asset: click the button that applies them. It looks for a
     * button named Apply / Submit / Search / Done; if there is none, "Apply Filters" is clicked again.
     * Returns what was clicked.
     */
    public String confirmFilters() {
        for (String name : new String[]{"Apply", "Submit", "Search", "Done"}) {
            By button = By.xpath("//button[normalize-space()='" + name + "']");
            WebElement found = firstDisplayed(button);
            if (found != null) {
                System.out.println("[live alert] click: '" + name + "' button");
                click(found);
                pause(1500);
                return name;
            }
        }
        System.out.println("[live alert] click: Apply Filters (again, to apply)");
        click(waitDisplayed(applyFiltersButton, "Apply Filters button"));
        pause(1500);
        return "Apply Filters";
    }

    private By optionSpan(String text) {
        return By.xpath("//span[contains(@class,'flex-1')][contains(@class,'truncate')][normalize-space()='" + text + "']");
    }

    /** Leaf element whose text contains this text, ignoring upper/lower case. */
    private static String leaf(String lowerText) {
        return "//*[not(*)][contains(translate(normalize-space(.),"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'" + lowerText + "')]";
    }

    private WebElement waitDisplayed(By by, String what) {
        WebElement[] found = new WebElement[1];
        waitFor(10, () -> (found[0] = firstDisplayed(by)) != null);
        if (found[0] == null) {
            throw new AssertionError("Not found on the page: " + what + "  [" + by + "]");
        }
        return found[0];
    }

    private boolean waitFor(int seconds, java.util.function.BooleanSupplier condition) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            try {
                if (condition.getAsBoolean()) {
                    return true;
                }
            } catch (StaleElementReferenceException e) {
                // try again
            }
            pause(200);
        } while (System.currentTimeMillis() < end);
        return false;
    }

    // ------------------------------------------------------------------ helpers

    /** Scrolls to the element and clicks it; if something covers it, clicks through JavaScript. */
    private void click(WebElement element) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        try {
            js.executeScript("arguments[0].scrollIntoView({block:'center', inline:'nearest'});", element);
            element.click();
        } catch (ElementNotInteractableException e) {
            js.executeScript("arguments[0].click();", element);
        }
    }

    private String pageText() {
        return clean(driver.findElement(By.tagName("body")).getText());
    }

    /** Collapses all white space, including non-breaking spaces. */
    private static String clean(String text) {
        return text == null ? "" : text.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private static int seconds(String key, int fallback) {
        try {
            return Integer.parseInt(ConfigReader.get(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}