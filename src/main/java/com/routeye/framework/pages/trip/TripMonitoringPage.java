package com.routeye.framework.pages.trip;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.PageWaits;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.WheelInput;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trip Monitoring screen (Trips -> Trip Monitoring, address /trips/trip-monitoring).
 *
 * What is on it:
 *   - the module tabs along the top: Trip Monitoring, Trip Dashboard, Trip Configuration, Trip Creation,
 *     Trip Forceful Actions
 *   - the status tabs with their counts: Active, Created, Cancelled, Completed, Total Trips
 *   - the Trips list on the left (search box, date range, one card per trip: "Trip ID : ...", Primary Device ID,
 *     buttons Report / Trackplay / Share Trip / Unlock / Passcode). The list loads 10 trips at a time and
 *     loads more when it is scrolled to the bottom.
 *   - the detail panel on the right: tabs Trip & Location, Trip Information, Alert Configuration, Track History,
 *     Payments & docs, Alerts/Events, Reports, and the LIVE INFO box for the selected trip
 *   - "Refresh In: mm:ss", a countdown to the next automatic refresh
 *
 * Everything is found by the text the person sees. When the same text exists more than once on the page (for
 * example a menu item that is hidden), the first one that is VISIBLE is used.
 * Nothing here clicks Passcode, Trip Action or Create Trip. Unlock is only used by unlockWith... methods,
 * which the test calls on purpose.
 */
public class TripMonitoringPage extends BasePage {

    public static final String ACTIVE = "Active";
    public static final String CREATED = "Created";
    public static final String CANCELLED = "Cancelled";
    public static final String COMPLETED = "Completed";
    public static final String TOTAL = "Total Trips";

    public static final String TAB_MONITORING = "Trip Monitoring";
    public static final String TAB_DASHBOARD = "Trip Dashboard";
    public static final String TAB_CONFIGURATION = "Trip Configuration";
    public static final String TAB_CREATION = "Trip Creation";
    public static final String TAB_FORCEFUL = "Trip Forceful Actions";

    public static final String DETAIL_LOCATION = "Trip & Location";
    public static final String DETAIL_INFORMATION = "Trip Information";
    public static final String DETAIL_ALERT_CONFIG = "Alert Configuration";
    public static final String DETAIL_TRACK_HISTORY = "Track History";
    public static final String DETAIL_PAYMENTS = "Payments & docs";
    public static final String DETAIL_ALERTS = "Alerts/Events";
    public static final String DETAIL_REPORTS = "Reports";

    private static final String PATH = "/trips/trip-monitoring";
    private static final Pattern TRIP_ID = Pattern.compile("Trip ID\\s*:\\s*(\\d+)");
    private static final Pattern PRIMARY_DEVICE = Pattern.compile("Primary Device ID\\s*:\\s*(\\S+)");
    private static final Pattern REFRESH = Pattern.compile("Refresh In:\\s*(\\d+):(\\d+)");

    private final By searchInput = By.xpath(
            "//input[contains(@placeholder,'Search for trips') or contains(@placeholder,'Search trips')]");
    private final By allTripsLoaded = By.xpath("//*[normalize-space(text())='All trips loaded']");

    public TripMonitoringPage(WebDriver driver) {
        super(driver);
    }

    // ------------------------------------------------------------------ opening

    /** Opens Trip Monitoring by its address and waits until the status tabs are showing. */
    public TripMonitoringPage open() {
        boolean leftLoginPage = PageWaits.until(driver,
                () -> !getCurrentUrl().toLowerCase().contains("/auth/login"));
        if (!leftLoginPage) {
            throw new IllegalStateException("Login did not complete - still on the login page: "
                    + getCurrentUrl() + ". Check test.username / test.password.");
        }
        driver.get(ConfigReader.get("base.url") + PATH);
        return waitUntilLoaded();
    }

    /**
     * Gets to a clean Trip Monitoring screen without reloading when it is already there:
     * the search box is emptied. Reloads when the browser is somewhere else, or when a dialog was left open.
     */
    public TripMonitoringPage openWithoutReloading() {
        if (!(getCurrentUrl().toLowerCase().contains(PATH) && statusChip(TOTAL) != null) || isAnyDialogOpen()) {
            return open();
        }
        String typed = waitUtils.waitForVisible(searchInput).getAttribute("value");
        if (typed != null && !typed.isEmpty()) {
            search("");
        }
        return this;
    }

    public TripMonitoringPage waitUntilLoaded() {
        boolean loaded = PageWaits.until(driver, () -> statusChip(TOTAL) != null);
        if (!loaded) {
            throw new IllegalStateException("Trip Monitoring did not finish loading (no status tabs): " + getCurrentUrl());
        }
        return this;
    }

    public boolean isOpen() {
        return PageWaits.urlContains(driver, PATH) && PageWaits.until(driver, () -> statusChip(TOTAL) != null);
    }

    public boolean isOnTripMonitoringUrl() {
        return getCurrentUrl().toLowerCase().contains(PATH);
    }

    public void goBack() {
        driver.navigate().back();
        waitUntilLoaded();
    }

    // ------------------------------------------------------------------ page text helpers

    /** Every non-empty line of text on the page right now. */
    public List<String> pageLines() {
        List<String> lines = new ArrayList<>();
        for (String line : driver.findElement(By.tagName("body")).getText().split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Checks a condition again and again for up to this many milliseconds. */
    private boolean pollFor(long millis, java.util.function.BooleanSupplier condition) {
        long end = System.currentTimeMillis() + millis;
        do {
            try {
                if (condition.getAsBoolean()) {
                    return true;
                }
            } catch (WebDriverException e) {
                // the page is changing - try again
            }
            pause(250);
        } while (System.currentTimeMillis() < end);
        return false;
    }

    /** The first VISIBLE element matching the locator (a hidden copy of the same text is skipped), or null. */
    private WebElement firstShown(By by) {
        return withoutImplicitWait(() -> {
            for (WebElement element : driver.findElements(by)) {
                try {
                    if (element.isDisplayed()) {
                        return element;
                    }
                } catch (StaleElementReferenceException e) {
                    // re-drawn while we looked - skip it
                }
            }
            return null;
        });
    }

    /** Clicks the first visible match like a person would; says clearly what was not found. */
    private void tap(By locator, String what) {
        System.out.println("[step] " + what);
        PageWaits.until(driver, () -> firstShown(locator) != null);
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int attempt = 0; attempt < 3; attempt++) {
            WebElement element = firstShown(locator);
            if (element == null) {
                break;
            }
            try {
                js.executeScript("arguments[0].scrollIntoView({block:'center'});", element);
                UiPacer.act(driver, element, "Click " + what);
                try {
                    element.click();
                } catch (StaleElementReferenceException e) {
                    throw e;
                } catch (WebDriverException e) {
                    js.executeScript("arguments[0].click();", element);
                }
                return;
            } catch (StaleElementReferenceException e) {
                pause(300); // re-drawn - find it again
            }
        }
        throw new IllegalStateException("Not found on the page: " + what + " (" + locator + ") on " + getCurrentUrl()
                + ". Buttons visible right now: " + visibleButtons());
    }

    /** The text of the buttons that are visible right now (for error messages). */
    private List<String> visibleButtons() {
        List<String> texts = new ArrayList<>();
        try {
            Object found = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(
                    "return Array.from(document.querySelectorAll('button')).filter(function(b){"
                            + "return b.offsetWidth || b.offsetHeight || b.getClientRects().length;})"
                            + ".map(function(b){ return (b.innerText || '').replace(/\\s+/g,' ').trim()"
                            + " + (b.disabled ? ' [disabled]' : ''); }).filter(function(t){ return t; }).slice(0, 30);"));
            if (found instanceof List) {
                for (Object text : (List<?>) found) {
                    texts.add(String.valueOf(text));
                }
            }
        } catch (WebDriverException e) {
            texts.add("(could not read: " + e.getClass().getSimpleName() + ")");
        }
        return texts;
    }

    // ------------------------------------------------------------------ module tabs

    private By moduleTab(String name) {
        return By.xpath("//a[normalize-space()='" + name + "'] | //button[normalize-space()='" + name + "']"
                + " | //*[@role='tab'][normalize-space()='" + name + "']");
    }

    /** Clicks a module tab (Trip Dashboard, Trip Configuration...). */
    public void openModuleTab(String name) {
        tap(moduleTab(name), "module tab '" + name + "'");
    }

    // ------------------------------------------------------------------ status tabs (Active / Created / ...)

    // Finds the tab whose text is "<number> <label>" (e.g. "02 Active"). A card's own "Active" badge has no
    // number in front, so it is never taken for the tab. Returns the innermost such element, or null.
    private static final String FIND_STATUS_CHIP =
            "var label = arguments[0];"
                    + "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var re = new RegExp('^(\\\\d+)\\\\s*' + label + '$', 'i');"
                    + "var matches = [];"
                    + "document.querySelectorAll('button,a,div,span,li,p').forEach(function(e){"
                    + "  if (!vis(e)) return;"
                    + "  var t = (e.innerText || '').replace(/\\s+/g, ' ').trim();"
                    + "  if (re.test(t)) matches.push(e);"
                    + "});"
                    + "if (!matches.length) return null;"
                    + "return matches.find(function(c){ return !matches.some(function(o){ return o !== c && c.contains(o); }); }) || matches[0];";

    private WebElement statusChip(String label) {
        return withoutImplicitWait(() -> {
            Object found = ((JavascriptExecutor) driver).executeScript(FIND_STATUS_CHIP, label);
            return found instanceof WebElement ? (WebElement) found : null;
        });
    }

    /** The number on a status tab (Active, Created, Cancelled, Completed, Total Trips), or null if it shows none. */
    public Integer statusCount(String label) {
        WebElement chip = statusChip(label);
        if (chip == null) {
            return null;
        }
        Matcher m = Pattern.compile("^(\\d+)").matcher(chip.getText().replaceAll("\\s+", " ").trim());
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    /** The line above the list, such as "Showing active Trips" (empty if it is not showing). */
    public String listHeading() {
        for (String line : pageLines()) {
            String lower = line.toLowerCase();
            if (lower.startsWith("showing") && lower.contains("trip")) {
                return line;
            }
        }
        return "";
    }

    private static boolean headingMatches(String label, String heading) {
        String lower = heading.toLowerCase();
        switch (label) {
            case ACTIVE:
                return lower.contains("active");
            case CREATED:
                return lower.contains("created");
            case CANCELLED:
                return lower.contains("cancelled") || lower.contains("canceled");
            case COMPLETED:
                return lower.contains("completed");
            default:
                return lower.contains("all") || lower.contains("total");
        }
    }

    /** Waits until the trips on the screen stop changing (the list is re-drawn after a tab is clicked). */
    private void settleList() {
        List<String> last = tripIds();
        for (int i = 0; i < 10; i++) {
            pause(500);
            List<String> now = tripIds();
            if (now.equals(last)) {
                return;
            }
            last = now;
        }
    }

    /**
     * Clicks a status tab and waits for the list to follow. A tab that is already selected is NOT clicked
     * again: clicking Active while Active is showing switches the list to all trips.
     */
    public void selectStatus(String label) {
        PageWaits.until(driver, () -> statusChip(label) != null);
        String heading = listHeading();
        if (!heading.isEmpty() && headingMatches(label, heading)) {
            System.out.println("[trip monitoring] '" + label + "' is already selected (\"" + heading + "\") - not clicked again");
            settleList();
            return;
        }
        WebElement chip = statusChip(label);
        if (chip == null) {
            throw new IllegalStateException("Not found on the page: status tab '" + label + "' on " + getCurrentUrl());
        }
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].scrollIntoView({block:'center'});", chip);
        UiPacer.act(driver, chip, "Click status tab: " + label);
        try {
            chip.click();
        } catch (WebDriverException e) {
            js.executeScript("arguments[0].click();", chip);
        }
        boolean followed = pollFor(8000, () -> headingMatches(label, listHeading()));
        System.out.println("[trip monitoring] list heading after clicking " + label + ": \"" + listHeading() + "\""
                + (followed ? "" : " (it did not change as expected)"));
        settleList();
        UiPacer.result(driver, label + " tab selected - list refreshed");
    }

    // ------------------------------------------------------------------ the trips list

    /** Trip ids on the page right now, in order of appearance, without repeats. */
    public List<String> tripIds() {
        Set<String> ids = new LinkedHashSet<>();
        Matcher m = TRIP_ID.matcher(driver.findElement(By.tagName("body")).getText());
        while (m.find()) {
            ids.add(m.group(1));
        }
        return new ArrayList<>(ids);
    }

    /**
     * Scrolls the trips list down like a person with a mouse wheel: the last card is brought into view and a REAL
     * wheel scroll is sent over it (the list loads more when the browser reports a real scroll), followed by a
     * script scroll of the scrollable box and the End key as extra nudges.
     */
    private void scrollTripListToBottom() {
        List<WebElement> cards = withoutImplicitWait(() -> driver.findElements(By.xpath(
                "//*[starts-with(normalize-space(.),'Trip ID') and not(.//*[starts-with(normalize-space(.),'Trip ID')])]")));
        if (cards.isEmpty()) {
            return;
        }
        WebElement last = cards.get(cards.size() - 1);
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int step = 0; step < 3; step++) {
            try {
                js.executeScript("arguments[0].scrollIntoView({block:'end'});", last);
                new Actions(driver)
                        .scrollFromOrigin(WheelInput.ScrollOrigin.fromElement(last), 0, 600)
                        .perform();
            } catch (WebDriverException e) {
                // the wheel could not be sent from this element - the script scroll below still runs
            }
            js.executeScript("var box = arguments[0];"
                    + "while (box && box !== document.body) {"
                    + "  var cs = getComputedStyle(box);"
                    + "  if (/(auto|scroll)/.test(cs.overflowY) && box.scrollHeight > box.clientHeight + 5) {"
                    + "    box.scrollTop = box.scrollHeight; break;"
                    + "  }"
                    + "  box = box.parentElement;"
                    + "}", last);
            pause(500);
        }
    }

    /** Loads the whole list when there is no number to compare with (see the other loadAllTrips). */
    public List<String> loadAllTrips() {
        return loadAllTrips(null);
    }

    /**
     * Scrolls the Trips list down until every trip is loaded: "All trips loaded" shows, the number of trips
     * reaches {@code expected} (the number on the status tab), or nothing new appears for 3 scrolls in a row
     * (each scroll waits up to 3 seconds - the list loads 10 trips at a time from the server).
     */
    public List<String> loadAllTrips(Integer expected) {
        int idleRounds = 0;
        for (int round = 0; round < 40; round++) {
            List<String> ids = tripIds();
            if (expected != null && ids.size() >= expected) {
                return ids;
            }
            if (isShownNow(allTripsLoaded)) {
                return ids;
            }
            int before = ids.size();
            scrollTripListToBottom();
            boolean grew = pollFor(3000, () -> tripIds().size() > before || isShownNow(allTripsLoaded));
            if (grew) {
                idleRounds = 0;
            } else if (++idleRounds >= 3) {
                break;
            }
        }
        return tripIds();
    }

    /** Types into the trip search box (an empty string clears it). */
    public void search(String term) {
        WebElement box = waitUtils.waitForVisible(searchInput);
        UiPacer.act(driver, box, term.isEmpty() ? "Clear the trip search box" : "Search trips: " + term);
        box.click();
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(term.isEmpty() ? Keys.BACK_SPACE : term);
        pause(800); // the list re-draws
        if (term.isEmpty()) {
            // clearing reloads the list from the server - wait until the trips (and the counts) are back
            if (!waitUntilAnyTrips()) {
                System.out.println("[trip monitoring] the list did not come back after clearing the search - clearing again");
                box.click();
                box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
                box.sendKeys(Keys.DELETE);
                waitUntilAnyTrips();
            }
        }
    }

    /** Waits (up to 12 seconds) until the list shows at least one trip. */
    public boolean waitUntilAnyTrips() {
        return pollFor(12000, () -> !tripIds().isEmpty());
    }

    /** Waits until the list shows exactly these trip ids (as a set). */
    public boolean waitUntilTripsAre(List<String> expected) {
        return PageWaits.until(driver, () -> new LinkedHashSet<>(tripIds()).equals(new LinkedHashSet<>(expected)));
    }

    /** Waits until the list shows no trip at all. */
    public boolean waitUntilNoTrips() {
        return PageWaits.until(driver, () -> tripIds().isEmpty());
    }

    // ------------------------------------------------------------------ one trip

    // The innermost element that holds this trip id's digits
    private String idHolderXPath(String tripId) {
        return "//*[contains(normalize-space(.),'" + tripId + "') and not(.//*[contains(normalize-space(.),'"
                + tripId + "')])]";
    }

    // The card of this trip: the innermost box around the id that also holds the Report button
    private String cardXPath(String tripId) {
        return "(" + idHolderXPath(tripId) + "/ancestor::*[.//button[normalize-space()='Report']])[last()]";
    }

    /** All the text on one trip's card ("Trip ID : ...", status, route, Primary Device ID, ...). */
    public String cardText(String tripId) {
        return waitUtils.waitForVisible(By.xpath(cardXPath(tripId))).getText();
    }

    /** The Primary Device ID written on a trip's card, or null. */
    public String primaryDeviceOf(String tripId) {
        Matcher m = PRIMARY_DEVICE.matcher(cardText(tripId));
        return m.find() ? m.group(1) : null;
    }

    /** True if this trip's card has a button with this name (Report, Trackplay, Share Trip, Unlock, Passcode). */
    public boolean cardHasButton(String tripId, String button) {
        return firstShown(By.xpath(cardXPath(tripId) + "//button[normalize-space()='" + button + "']")) != null;
    }

    /**
     * Selects a trip by clicking its card. Different spots of the card are tried one after another (the id, the
     * route, the Primary Device line, the card's own corner) until the detail tabs (Trip Information) show up.
     * Buttons on the card are never clicked.
     */
    public void selectTrip(String tripId) {
        By detailTab = By.xpath("//*[normalize-space(text())='" + DETAIL_INFORMATION + "']");
        String card = cardXPath(tripId);
        By[] spots = {
                By.xpath(idHolderXPath(tripId)),
                By.xpath(card + "//*[starts-with(normalize-space(.),'Primary Device ID') and not(.//*[starts-with(normalize-space(.),'Primary Device ID')])]"),
                By.xpath(card + "//*[contains(normalize-space(.),'\u2192') or .//*[local-name()='svg']][not(self::button)][1]"),
                By.xpath(card)
        };
        String[] names = {"the trip id", "the Primary Device line", "the route", "the card"};
        for (int i = 0; i < spots.length; i++) {
            if (firstShown(spots[i]) == null) {
                continue;
            }
            tap(spots[i], "trip card " + tripId + " (" + names[i] + ")");
            if (pollFor(3000, () -> firstShown(detailTab) != null)) {
                UiPacer.result(driver, "Trip " + tripId + " selected - detail tabs are showing");
                return;
            }
            System.out.println("[trip monitoring] clicking " + names[i] + " did not show the detail tabs - trying another spot");
        }
        System.out.println("[trip monitoring] trip " + tripId + " clicked but the detail tabs did not show");
    }

    /** The lines shown under "LIVE INFO" (the device and its live values), or an empty list if the box is missing. */
    public List<String> liveInfoLines() {
        List<String> lines = pageLines();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).toUpperCase().startsWith("LIVE INFO")) {
                return new ArrayList<>(lines.subList(i + 1, Math.min(lines.size(), i + 12)));
            }
        }
        return new ArrayList<>();
    }

    public boolean isLiveInfoShown() {
        return PageWaits.until(driver, () -> !liveInfoLines().isEmpty());
    }

    // The handle on the left edge of the map that opens / closes the detail panel: a visible button with a
    // chevron icon, sitting in the left part of the screen to the right of the trips list.
    private static final String FIND_PANEL_HANDLE =
            "var cands = Array.from(document.querySelectorAll('button,div,span')).filter(function(e){"
                    + "  if (!e.offsetParent) return false;"
                    + "  var svg = e.querySelector('svg');"
                    + "  if (!svg || (e.innerText || '').trim()) return false;"
                    + "  var c = ((svg.getAttribute('class') || '') + ' ' + (e.getAttribute('class') || '')).toLowerCase();"
                    + "  if (c.indexOf('chevron') < 0 && c.indexOf('arrow') < 0) return false;"
                    + "  var r = e.getBoundingClientRect();"
                    + "  return r.width > 8 && r.width < 80 && r.left > 450 && r.left < window.innerWidth * 0.6"
                    + "      && r.top > 250 && r.top < window.innerHeight - 100;"
                    + "});"
                    + "return cands.length ? cands[0] : null;";

    /** Opens the detail panel if it is collapsed (the tabs Trip & Location, Trip Information... are hidden then). */
    private void expandDetailPanel(By tab) {
        if (pollFor(2500, () -> firstShown(tab) != null)) {
            return;
        }
        Object handle = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_PANEL_HANDLE));
        if (handle instanceof WebElement) {
            System.out.println("[step] detail tabs are hidden - opening the collapsed detail panel");
            UiPacer.act(driver, (WebElement) handle, "Open the detail panel");
            try {
                ((WebElement) handle).click();
            } catch (WebDriverException e) {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", handle);
            }
            pollFor(4000, () -> firstShown(tab) != null);
        }
    }

    /** Clicks one of the detail tabs (Trip & Location, Trip Information, ...), opening the panel first if needed. */
    public void openDetailTab(String name) {
        By tab = By.xpath("//*[normalize-space(text())='" + name + "']");
        expandDetailPanel(tab);
        if (firstShown(tab) == null) {
            throw new IllegalStateException("Detail tab '" + name + "' is not visible even after opening the detail panel on "
                    + getCurrentUrl());
        }
        tap(tab, "detail tab '" + name + "'");
        pause(500);
    }

    // ------------------------------------------------------------------ the device dropdown (Report, Trackplay, Unlock)
    //
    // Report, Trackplay and Unlock all start with a dialog that asks for a device: open the dropdown, pick the
    // device, then press the dialog's button.

    private final By selectDeviceBox = By.xpath("//*[@role='combobox'][.//*[normalize-space(text())='Select Device']]");
    private final By deviceOption = By.xpath("//*[@role='option']");

    // Options of a dropdown that has no role="option": the entries in the same box as its "Search options..." field
    private static final String FIND_SEARCHABLE_OPTIONS =
            "var input = document.querySelector(\"input[placeholder='Search options...']\");"
                    + "if (!input) return [];"
                    + "var box = input;"
                    + "for (var i = 0; i < 6 && box.parentElement; i++) {"
                    + "  box = box.parentElement;"
                    + "  var leaves = Array.from(box.querySelectorAll('*')).filter(function(e){"
                    + "    var t = (e.innerText || '').trim();"
                    + "    return !e.children.length && e.offsetParent !== null && t && e !== input && t !== 'Select Device';});"
                    + "  if (leaves.length) return leaves;"
                    + "}"
                    + "return [];";

    // The box of the dialog that is open: the nearest box around its Cancel button that holds a second button
    // too. Returns the first enabled button other than Cancel / Close, or null.
    private static final String FIND_DIALOG_ACTION =
            "var cancel = Array.from(document.querySelectorAll('button')).find(function(b){"
                    + "  return b.offsetParent !== null && (b.innerText || '').trim().toLowerCase() === 'cancel';});"
                    + "if (!cancel) return null;"
                    + "var root = cancel.parentElement;"
                    + "for (var i = 0; i < 10 && root; i++) {"
                    + "  if (root.querySelectorAll('button').length >= 2) break;"
                    + "  root = root.parentElement;"
                    + "}"
                    + "if (!root) return null;"
                    + "var buttons = Array.from(root.querySelectorAll('button')).filter(function(b){"
                    + "  var t = (b.innerText || '').trim().toLowerCase();"
                    + "  return b.offsetParent !== null && t && t !== 'cancel' && t !== 'close';});"
                    + "return buttons.find(function(b){ return !b.disabled; }) || null;";

    private WebElement deviceDropdownTrigger() {
        WebElement box = firstShown(selectDeviceBox);
        return box != null ? box : firstShown(By.xpath("//*[not(*)][normalize-space()='Select Device']"));
    }

    private List<WebElement> deviceOptions() {
        return withoutImplicitWait(() -> {
            List<WebElement> shown = new ArrayList<>();
            for (WebElement option : driver.findElements(deviceOption)) {
                try {
                    if (option.isDisplayed()) {
                        shown.add(option);
                    }
                } catch (StaleElementReferenceException e) {
                    // re-rendered while we looked - ignore this one
                }
            }
            if (shown.isEmpty()) {
                Object found = ((JavascriptExecutor) driver).executeScript(FIND_SEARCHABLE_OPTIONS);
                if (found instanceof List) {
                    for (Object element : (List<?>) found) {
                        if (element instanceof WebElement) {
                            shown.add((WebElement) element);
                        }
                    }
                }
            }
            return shown;
        });
    }

    /** True once a "Select Device" dropdown is showing. */
    public boolean isDeviceDialogShown() {
        return PageWaits.until(driver, () -> deviceDropdownTrigger() != null);
    }

    /**
     * Opens the device dropdown (if its list is not already open) and picks a device from it: the preferred
     * one when it is in the list (the trip's own primary device), otherwise the first. Returns the device chosen.
     */
    public String selectReportDevice(String preferredDevice) {
        if (deviceOptions().isEmpty()) {
            WebElement trigger = deviceDropdownTrigger();
            if (trigger == null) {
                throw new IllegalStateException("No 'Select Device' dropdown is showing on " + getCurrentUrl());
            }
            UiPacer.act(driver, trigger, "Open the Select Device dropdown");
            try {
                trigger.click();
            } catch (WebDriverException e) {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", trigger);
            }
        }
        if (!PageWaits.until(driver, () -> !deviceOptions().isEmpty())) {
            throw new IllegalStateException("The Select Device dropdown shows no devices to choose from on " + getCurrentUrl());
        }
        List<WebElement> options = deviceOptions();
        WebElement pick = options.get(0);
        if (preferredDevice != null) {
            for (WebElement option : options) {
                if (option.getText().contains(preferredDevice)) {
                    pick = option;
                    break;
                }
            }
        }
        String chosen = pick.getText().trim();
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].scrollIntoView({block:'nearest'});", pick);
        UiPacer.act(driver, pick, "Select device: " + chosen + " (" + options.size() + " in the dropdown)");
        try {
            pick.click();
        } catch (WebDriverException e) {
            js.executeScript("arguments[0].click();", pick);
        }
        return chosen;
    }

    /**
     * Clicks the dialog's own button after a device was chosen (whatever it is called, except Cancel / Close),
     * waiting up to 8 seconds for it to be enabled. Returns its text, or null if the dialog has none.
     */
    public String confirmDeviceDialog() {
        long end = System.currentTimeMillis() + 8000;
        do {
            Object found = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_DIALOG_ACTION));
            if (found instanceof WebElement) {
                WebElement button = (WebElement) found;
                String text = button.getText().trim();
                UiPacer.act(driver, button, "Click " + text);
                try {
                    button.click();
                } catch (WebDriverException e) {
                    ((JavascriptExecutor) driver).executeScript("arguments[0].click();", button);
                }
                return text;
            }
            pause(400);
        } while (System.currentTimeMillis() < end);
        return null;
    }

    // ------------------------------------------------------------------ Trackplay: trip card -> device -> Trackplay module

    private String originalWindow;
    private boolean openedInNewTab = false;

    /**
     * Clicks Trackplay on a trip's card. A dialog asks for a device: the trip's primary device is picked and the
     * dialog's button pressed (if it opens Trackplay by itself, nothing more is done). Returns the address of
     * Trackplay, which may have opened in the same tab or a new one (see returnFromOtherModule).
     */
    public String openTrackplayFor(String tripId) {
        String device = primaryDeviceOf(tripId);
        originalWindow = driver.getWindowHandle();
        Set<String> before = new HashSet<>(driver.getWindowHandles());
        tap(By.xpath(cardXPath(tripId) + "//button[normalize-space()='Trackplay']"), "Trackplay on trip " + tripId);

        boolean somethingHappened = pollFor(6000, () -> !isOnTripMonitoringUrl()
                || driver.getWindowHandles().size() > before.size() || deviceDropdownTrigger() != null);
        if (somethingHappened && isOnTripMonitoringUrl() && driver.getWindowHandles().size() == before.size()) {
            String chosen = selectReportDevice(device);
            System.out.println("[trip monitoring] Trackplay device chosen: " + chosen + " (trip's primary device: " + device + ")");
            String pressed = confirmDeviceDialog();
            System.out.println("[trip monitoring] Trackplay dialog button pressed: " + (pressed == null ? "(none - it should open by itself)" : pressed));
        }
        return waitForOtherModule(before);
    }

    /** Waits for another module to open (same tab or a new one), switches to it and returns its address. */
    private String waitForOtherModule(Set<String> windowsBefore) {
        PageWaits.until(driver, () -> !isOnTripMonitoringUrl() || driver.getWindowHandles().size() > windowsBefore.size());
        openedInNewTab = driver.getWindowHandles().size() > windowsBefore.size();
        if (openedInNewTab) {
            for (String handle : driver.getWindowHandles()) {
                if (!windowsBefore.contains(handle)) {
                    driver.switchTo().window(handle);
                }
            }
            pause(1000);
        }
        return getCurrentUrl();
    }

    /** Waits until the module that just opened has drawn something, then returns its visible text lines. */
    public List<String> waitForModuleContent() {
        pollFor(15000, () -> pageLines().size() > 15);
        pause(2500); // let it finish loading so it can be seen
        return pageLines();
    }

    public boolean reportOpenedInNewTab() {
        return openedInNewTab;
    }

    /** Goes back to Trip Monitoring from another module (closes the new tab, or browser Back). */
    public void returnFromOtherModule() {
        if (openedInNewTab) {
            driver.close();
            driver.switchTo().window(originalWindow);
            openedInNewTab = false;
        } else {
            driver.navigate().back();
        }
        waitUntilLoaded();
    }

    // ------------------------------------------------------------------ Report: trip card -> device -> report type
    //
    // Report (on a trip's card)  ->  "Select Device" dialog: pick a device, Generate Report
    //                            ->  "Select report type" dialog: Events Report / Distance Report / Cancel
    // Events Report opens the Events module and Distance Report the Distance module.

    private final By generateReportButton = By.xpath("//button[normalize-space()='Generate Report']");
    private final By eventsReportButton = By.xpath("//button[.//p[normalize-space()='Events Report']]");
    private final By distanceReportButton = By.xpath("//button[.//p[normalize-space()='Distance Report']]");
    private final By cancelButton = By.xpath("//button[normalize-space()='Cancel']");

    /** Clicks Report on this trip's card. */
    public void openReportFor(String tripId) {
        tap(By.xpath(cardXPath(tripId) + "//button[normalize-space()='Report']"), "Report on trip " + tripId);
    }

    /** True once the "Select report type" dialog is showing with both choices. */
    public boolean isReportTypeDialogShown() {
        return PageWaits.until(driver, () -> isShownNow(eventsReportButton) && isShownNow(distanceReportButton));
    }

    /** True if any step of the Report dialogs is on screen right now. Answers instantly. */
    public boolean isReportDialogOpen() {
        return deviceDropdownTrigger() != null || isShownNow(generateReportButton)
                || isShownNow(eventsReportButton) || isShownNow(distanceReportButton);
    }

    /** True if a Report, Share Trip or Unlock dialog is on screen right now. Answers instantly. */
    public boolean isAnyDialogOpen() {
        return isReportDialogOpen() || firstShown(shareDialogText) != null || firstShown(shareCopyButton) != null || firstShown(unlockDeviceTitle) != null
                || firstShown(otpTitle) != null;
    }

    /** True if a Cancel button is on screen right now. Answers instantly. */
    public boolean hasCancelButtonNow() {
        return isShownNow(cancelButton);
    }

    /** Clicks Generate Report (it stays disabled until a device is chosen). */
    public void clickGenerateReport() {
        tap(generateReportButton, "Generate Report");
    }

    /**
     * Clicks "Events Report" or "Distance Report" and returns the address it opened. The module may open in the
     * same tab or in a new one; either way the browser ends up looking at it (see returnFromReportModule).
     */
    public String chooseReportType(boolean events) {
        originalWindow = driver.getWindowHandle();
        Set<String> before = new HashSet<>(driver.getWindowHandles());
        tap(events ? eventsReportButton : distanceReportButton, events ? "Events Report" : "Distance Report");
        return waitForOtherModule(before);
    }

    /** Goes back to Trip Monitoring from the Events / Distance module (closes the new tab, or browser Back). */
    public void returnFromReportModule() {
        returnFromOtherModule();
    }

    /** Clicks Cancel in whichever dialog is showing and waits for the dialogs to go. */
    public boolean cancelReportDialog() {
        tap(cancelButton, "Cancel");
        return PageWaits.until(driver, () -> !isReportDialogOpen());
    }

    // ------------------------------------------------------------------ Share Trip

    // the button reads "Copy" and turns into "Copied" after it is pressed
    private final By shareCopyButton = By.xpath("//button[normalize-space()='Copy' or normalize-space()='Copied']");
    private final By shareDialogText = By.xpath(
            "//*[contains(normalize-space(.),'Anyone with this link') and not(*[contains(normalize-space(.),'Anyone with this link')])]");

    // Clicks the X of the Share Trip dialog: the "x" sign (a span with the text of a multiplication sign, or an
    // icon-only button) in the nearest box around the dialog's text. The button around the sign is clicked.
    private static final String CLICK_SHARE_CLOSE =
            "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var phrase = 'Anyone with this link';"
                    + "var hits = Array.from(document.querySelectorAll('*')).filter(function(e){"
                    + "  return vis(e) && (e.innerText || '').indexOf(phrase) >= 0;});"
                    + "var t = hits.find(function(e){ return !hits.some(function(o){ return o !== e && e.contains(o); }); });"
                    + "if (!t) return false;"
                    + "var box = t;"
                    + "for (var i = 0; i < 8 && box; i++) {"
                    + "  var x = Array.from(box.querySelectorAll('*')).find(function(e){"
                    + "    if (!vis(e)) return false;"
                    + "    var txt = (e.innerText || '').trim();"
                    + "    return !e.children.length && (txt === '\\u00d7' || txt === 'x' || txt === 'X' || txt === '\\u2715');});"
                    + "  if (!x) {"
                    + "    x = Array.from(box.querySelectorAll('button')).find(function(b){"
                    + "      return b.offsetParent !== null && !(b.innerText || '').trim() && b.querySelector('svg');});"
                    + "  }"
                    + "  if (x) { (x.closest('button') || x).click(); return true; }"
                    + "  box = box.parentElement;"
                    + "}"
                    + "return false;";

    /** Clicks Share Trip on this trip's card. */
    public void openShareFor(String tripId) {
        tap(By.xpath(cardXPath(tripId) + "//button[normalize-space()='Share Trip']"), "Share Trip on trip " + tripId);
    }

    /** True once the Share Trip dialog (with its Copy button) is showing. */
    public boolean isShareDialogShown() {
        return pollFor(8000, () -> firstShown(shareCopyButton) != null);
    }

    /** The link shown in the Share Trip dialog (the text box that holds ".../share-trip/..."), or "". */
    public String shareLink() {
        String[] link = {""};
        pollFor(6000, () -> {
            Object value = ((JavascriptExecutor) driver).executeScript(
                    "var box = Array.from(document.querySelectorAll('input')).find(function(i){"
                            + "return i.offsetParent !== null && /share-trip/i.test(i.value || '');});"
                            + "return box ? box.value : '';");
            link[0] = value == null ? "" : String.valueOf(value).trim();
            return !link[0].isEmpty();
        });
        return link[0];
    }

    /** Clicks the Copy button of the Share Trip dialog. */
    public void clickCopyLink() {
        tap(shareCopyButton, "Copy (the share link)");
        pause(500);
    }

    /** Closes the Share Trip dialog with its X and waits until the dialog is really gone. */
    public boolean closeShareDialog() {
        System.out.println("[step] X (close the Share Trip dialog)");
        Object clicked = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(CLICK_SHARE_CLOSE));
        if (!Boolean.TRUE.equals(clicked)) {
            System.out.println("[trip monitoring] X not found - pressing Escape instead");
            new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        }
        boolean gone = pollFor(5000, () -> firstShown(shareDialogText) == null && firstShown(shareCopyButton) == null);
        if (gone) {
            UiPacer.result(driver, "Share Trip dialog closed");
        }
        return gone;
    }

    /** Opens an address in a new browser tab and switches to it. Returns the address it ended up on. */
    public String openInNewTab(String url) {
        originalWindow = driver.getWindowHandle();
        driver.switchTo().newWindow(WindowType.TAB);
        driver.get(url);
        pollFor(10000, () -> !pageLines().isEmpty());
        return getCurrentUrl();
    }

    /** Closes the tab opened by openInNewTab and returns to Trip Monitoring. */
    public void closeNewTab() {
        driver.close();
        driver.switchTo().window(originalWindow);
    }

    // ------------------------------------------------------------------ Unlock: device -> Unlock -> OTP -> Unlock
    //
    // Unlock (on a trip's card) -> "Select device to unlock": pick the device, Unlock
    //                          -> "OTP Security Verification": "Click to generate the OTP", the Unlock button
    //                             becomes enabled, Unlock sends the command.

    private final By unlockDeviceTitle = By.xpath("//*[not(*)][contains(normalize-space(.),'Select device to unlock')]");
    private final By otpTitle = By.xpath("//*[not(*)][contains(normalize-space(.),'OTP Security Verification')]");
    private final By generateOtpButton = By.xpath("//button[contains(normalize-space(.),'Click to generate the OTP')]");
    private final By otpInput = By.xpath("//input[contains(@placeholder,'6-digit OTP') or contains(@placeholder,'OTP')]");

    private By dialogButton(By title, String text) {
        String titleXPath = title.toString().replace("By.xpath: ", "");
        return By.xpath("(" + titleXPath + ")[1]/ancestor::*[.//button[normalize-space()='" + text + "']][1]"
                + "//button[normalize-space()='" + text + "']");
    }

    /** Clicks Unlock on this trip's card. */
    public void openUnlockFor(String tripId) {
        tap(By.xpath(cardXPath(tripId) + "//button[normalize-space()='Unlock']"), "Unlock on trip " + tripId);
    }

    public boolean isUnlockDeviceDialogShown() {
        return pollFor(8000, () -> firstShown(unlockDeviceTitle) != null);
    }

    /** Clicks Unlock in the "Select device to unlock" dialog. */
    public void clickUnlockInDeviceDialog() {
        tap(dialogButton(unlockDeviceTitle, "Unlock"), "Unlock (in the Select device dialog)");
    }

    public boolean isOtpDialogShown() {
        return pollFor(10000, () -> firstShown(otpTitle) != null);
    }

    /** Clicks the orange "Click to generate the OTP" button. */
    public void clickGenerateOtp() {
        tap(generateOtpButton, "Click to generate the OTP");
    }

    /** Types the OTP code into its box. */
    public void typeOtp(String otp) {
        WebElement box = waitUtils.waitForVisible(otpInput);
        UiPacer.act(driver, box, "Type the OTP");
        box.click();
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(otp);
    }

    /** Waits until the Unlock button of the OTP dialog is enabled. */
    public boolean waitUntilOtpUnlockEnabled(int seconds) {
        By unlock = dialogButton(otpTitle, "Unlock");
        return pollFor(seconds * 1000L, () -> {
            WebElement button = firstShown(unlock);
            return button != null && button.isEnabled() && button.getAttribute("disabled") == null;
        });
    }

    /** Clicks Unlock in the OTP dialog - this SENDS the unlock command. */
    public void clickUnlockInOtpDialog() {
        tap(dialogButton(otpTitle, "Unlock"), "Unlock (in the OTP dialog) - sends the unlock command");
    }

    /** True while the OTP dialog is still on screen. */
    public boolean isOtpDialogOpen() {
        return firstShown(otpTitle) != null;
    }

    /** Waits for the OTP dialog to close. */
    public boolean waitUntilOtpDialogCloses(int seconds) {
        return pollFor(seconds * 1000L, () -> firstShown(otpTitle) == null);
    }

    /** Cancels whichever Unlock dialog is showing. */
    public boolean cancelUnlockDialog() {
        By cancel = firstShown(otpTitle) != null ? dialogButton(otpTitle, "Cancel")
                : dialogButton(unlockDeviceTitle, "Cancel");
        if (firstShown(cancel) != null) {
            tap(cancel, "Cancel (the Unlock dialog)");
        } else {
            new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        }
        return pollFor(5000, () -> firstShown(otpTitle) == null && firstShown(unlockDeviceTitle) == null);
    }

    // ------------------------------------------------------------------ Passcode (SMS)
    //
    // Passcode (on a trip's card) -> "Trip passcode" dialog -> Generate passcode -> password box (the login
    // password) -> Generate -> "Your passcode" shows -> Send via SMS -> Send passcode.

    private final By passcodeTitle = By.xpath("//*[not(*)][normalize-space(.)='Trip passcode']");
    private final By passcodePasswordBox = By.id("trip-passcode-secret");

    // matches the button's text ignoring upper / lower case ("Generate passcode" = "Generate Passcode")
    private By buttonNamed(String text) {
        return By.xpath("//button[translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='"
                + text.toLowerCase() + "']");
    }

    /** Clicks Passcode on this trip's card. */
    public void openPasscodeFor(String tripId) {
        tap(By.xpath(cardXPath(tripId) + "//button[normalize-space()='Passcode']"), "Passcode on trip " + tripId);
    }

    public boolean isPasscodeDialogShown() {
        return pollFor(8000, () -> firstShown(passcodeTitle) != null);
    }

    /** Clicks "Generate passcode" (which asks for the password). */
    public void clickGeneratePasscode() {
        if (firstShown(passcodePasswordBox) != null) {
            System.out.println("[trip monitoring] the password box is already showing - 'Generate passcode' not needed");
            return;
        }
        System.out.println("[trip monitoring] buttons in the passcode dialog: " + visibleButtons());
        // there are two buttons with this text: the orange tab at the top and the blue button at the bottom -
        // the blue one (bg-[#1F3A8A]) is the one to press
        tap(By.xpath("//button[contains(@class,'1F3A8A') and translate(normalize-space(.),"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='generate passcode']"),
                "Generate passcode (the blue button)");
    }

    /** Types the password into the passcode password box (it starts read-only, so that is lifted first). */
    public boolean enterPasscodePassword(String password) {
        if (!pollFor(8000, () -> firstShown(passcodePasswordBox) != null)) {
            return false;
        }
        WebElement box = firstShown(passcodePasswordBox);
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].removeAttribute('readonly'); arguments[0].focus();", box);
        UiPacer.act(driver, box, "Enter the password");
        box.click();
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(password);
        String typed = box.getAttribute("value");
        if (typed == null || typed.isEmpty()) {
            // the page did not take the typing - set the value the way the page itself would see it
            js.executeScript("var el = arguments[0];"
                    + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                    + "el.dispatchEvent(new Event('input', {bubbles: true}));"
                    + "el.dispatchEvent(new Event('change', {bubbles: true}));", box, password);
            typed = box.getAttribute("value");
        }
        return typed != null && !typed.isEmpty();
    }

    /** Clicks the "Generate" button (it is enabled once the password is typed). */
    public void clickGenerate() {
        tap(buttonNamed("Generate"), "Generate");
    }

    /** True once "Your passcode" is showing. */
    public boolean isPasscodeShown() {
        return pollFor(15000, () -> firstShown(By.xpath("//*[not(*)][normalize-space(.)='Your passcode']")) != null);
    }

    /** The number of digits in the passcode on screen (the passcode itself is not returned or printed). */
    public int passcodeLength() {
        Object digits = ((JavascriptExecutor) driver).executeScript(
                "var label = Array.from(document.querySelectorAll('*')).find(function(e){"
                        + "return !e.children.length && (e.innerText || '').trim() === 'Your passcode';});"
                        + "if (!label || !label.nextElementSibling) return 0;"
                        + "return (label.nextElementSibling.innerText || '').replace(/\\D/g, '').length;");
        return digits == null ? 0 : ((Number) digits).intValue();
    }

    public void clickSendViaSms() {
        tap(buttonNamed("Send via SMS"), "Send via SMS");
    }

    public void clickSendPasscode() {
        tap(buttonNamed("Send passcode"), "Send passcode - sends the SMS");
    }

    /** Lines on screen that look like a result message (success / sent / fail / error / invalid). */
    public List<String> resultMessages() {
        List<String> found = new ArrayList<>();
        for (String line : pageLines()) {
            String l = line.toLowerCase();
            if (l.contains("success") || l.contains("sent") || l.contains("fail") || l.contains("error")
                    || l.contains("invalid") || l.contains("incorrect")) {
                found.add(line);
            }
        }
        return found;
    }

    /** Closes the Trip passcode dialog (its Close button, or the X). */
    public boolean closePasscodeDialog() {
        if (firstShown(buttonNamed("Close")) != null) {
            tap(buttonNamed("Close"), "Close (the Trip passcode dialog)");
        } else if (firstShown(passcodeTitle) != null) {
            new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        }
        return pollFor(5000, () -> firstShown(passcodeTitle) == null);
    }

    // ------------------------------------------------------------------ alert counts (trip vs Events report)

    private static final Pattern SHOWING_OF = Pattern.compile("Showing\\s+\\d+\\s*[-\u2013]\\s*\\d+\\s+of\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern RECORDS_LOADED = Pattern.compile("(\\d+)\\s+records?\\s+loaded", Pattern.CASE_INSENSITIVE);

    /**
     * The number of alerts on the trip's Alerts/Events tab: "Showing a-b of N" when the tab has it, else
     * "N records / alerts / events", else the number of table rows. Null when none of these is found.
     */
    public Integer alertCountOnTab() {
        // the table loads after the tab opens - wait until a number above 0 shows (up to 10 seconds)
        Integer[] seen = {null};
        pollFor(10000, () -> {
            seen[0] = readCountOnTab();
            return seen[0] != null && seen[0] > 0;
        });
        return seen[0];
    }

    private Integer readCountOnTab() {
        for (String line : pageLines()) {
            Matcher m = SHOWING_OF.matcher(line);
            if (m.find()) {
                return Integer.parseInt(m.group(1));
            }
        }
        for (String line : pageLines()) {
            Matcher m = Pattern.compile("(\\d+)\\s+(records?|alerts?|events?|results?)\\b", Pattern.CASE_INSENSITIVE).matcher(line);
            if (m.find()) {
                return Integer.parseInt(m.group(1));
            }
        }
        Long rows = (Long) withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(
                "return Array.from(document.querySelectorAll('tbody tr')).filter(function(r){"
                        + "return r.offsetParent !== null;}).length;"));
        return rows != null && rows > 0 ? rows.intValue() : null;
    }

    /** The "N records loaded" number on the Events report module, or null. */
    public Integer eventsReportCount() {
        Integer[] found = {null};
        pollFor(15000, () -> {
            for (String line : pageLines()) {
                Matcher m = RECORDS_LOADED.matcher(line);
                if (m.find()) {
                    found[0] = Integer.parseInt(m.group(1));
                    return true;
                }
            }
            return false;
        });
        return found[0];
    }

    // ------------------------------------------------------------------ export buttons
    //
    // Two kinds: the green download icon beside "Showing ... Trips" (exports the list on screen), and the
    // "Export" button inside a detail tab (Trip Information, Alerts/Events, Reports). Either may open a menu
    // of formats (PDF / Excel / CSV) or start a download straight away - the test finds out which.

    // The icon-only button next to the "Showing ... Trips" line
    private static final String FIND_LIST_EXPORT =
            "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var label = Array.from(document.querySelectorAll('*')).find(function(e){"
                    + "  return vis(e) && !e.children.length && /^showing .*trips$/i.test((e.innerText || '').trim());});"
                    + "if (!label) return null;"
                    + "var box = label.parentElement;"
                    + "for (var i = 0; i < 4 && box; i++) {"
                    + "  var b = Array.from(box.querySelectorAll('button')).find(function(x){"
                    + "    return vis(x) && !(x.innerText || '').trim() && x.querySelector('svg');});"
                    + "  if (b) return b;"
                    + "  box = box.parentElement;"
                    + "}"
                    + "return null;";

    /** Clicks the download icon beside "Showing ... Trips". */
    public void clickListExport() {
        System.out.println("[step] Export the trip list (download icon)");
        Object button = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_LIST_EXPORT));
        if (!(button instanceof WebElement)) {
            throw new IllegalStateException("The download icon beside 'Showing ... Trips' was not found. Buttons visible: "
                    + visibleButtons());
        }
        WebElement element = (WebElement) button;
        UiPacer.act(driver, element, "Click the list's download icon");
        try {
            element.click();
        } catch (WebDriverException e) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
        }
    }

    /** True if the list's download icon is on screen. */
    public boolean hasListExport() {
        return withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_LIST_EXPORT)) != null;
    }

    /** Clicks the "Export" button of the detail tab that is open. */
    public void clickTabExport() {
        tap(buttonNamed("Export"), "Export (detail tab)");
    }

    /** True if the detail tab has an Export button. */
    public boolean hasTabExport() {
        return firstShown(buttonNamed("Export")) != null;
    }

    // Visible, short entries that name a format: PDF, Excel / XLSX, CSV (a menu that just opened)
    private static final String FIND_FORMAT_OPTIONS =
            "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var wanted = arguments[0];"
                    + "var all = Array.from(document.querySelectorAll('button,a,li,div,span,p,[role=menuitem]')).filter(function(e){"
                    + "  if (!vis(e)) return false;"
                    + "  var t = (e.innerText || '').replace(/\\s+/g, ' ').trim().toLowerCase();"
                    + "  if (!t || t.length > 30) return false;"
                    + "  return /(^|\\W)(pdf|excel|xlsx|xls|csv)(\\W|$)/.test(t);});"
                    + "var leaves = all.filter(function(e){ return !all.some(function(o){ return o !== e && e.contains(o); }); });"
                    + "if (wanted === '') return leaves.map(function(e){ return (e.innerText || '').trim(); });"
                    + "var re = wanted === 'EXCEL' ? /excel|xlsx|xls/i : new RegExp(wanted, 'i');"
                    + "var hit = leaves.find(function(e){ return re.test(e.innerText || ''); });"
                    + "return hit ? [hit] : [];";

    /** Formats offered by the menu that is open right now: some of PDF, EXCEL, CSV (empty when there is no menu). */
    public List<String> exportFormatsOffered() {
        pause(500);
        Object found = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_FORMAT_OPTIONS, ""));
        Set<String> formats = new LinkedHashSet<>();
        if (found instanceof List) {
            for (Object text : (List<?>) found) {
                String t = String.valueOf(text).toLowerCase();
                if (t.contains("pdf")) {
                    formats.add("PDF");
                } else if (t.contains("excel") || t.contains("xls")) {
                    formats.add("EXCEL");
                } else if (t.contains("csv")) {
                    formats.add("CSV");
                }
            }
        }
        return new ArrayList<>(formats);
    }

    /** Clicks one format (PDF, EXCEL or CSV) in the export menu that is open. */
    public void clickExportFormat(String format) {
        System.out.println("[step] Export format " + format);
        Object found = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_FORMAT_OPTIONS, format));
        if (found instanceof List && !((List<?>) found).isEmpty() && ((List<?>) found).get(0) instanceof WebElement) {
            WebElement option = (WebElement) ((List<?>) found).get(0);
            UiPacer.act(driver, option, "Choose export format " + format);
            try {
                option.click();
            } catch (WebDriverException e) {
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", option);
            }
            return;
        }
        throw new IllegalStateException("The export menu has no '" + format + "' option");
    }

    // The Cancel / Export buttons of the column picker: the nearest box around the "... columns selected" text
    // that holds both. Returns [cancel, export] or null.
    private static final String FIND_PICKER_BUTTONS =
            "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var label = Array.from(document.querySelectorAll('*')).find(function(e){"
                    + "  return vis(e) && !e.children.length && /columns selected/i.test(e.innerText || '');});"
                    + "if (!label) return null;"
                    + "var box = label.parentElement;"
                    + "for (var i = 0; i < 12 && box; i++) {"
                    + "  var bs = Array.from(box.querySelectorAll('button')).filter(vis);"
                    + "  var cancel = bs.find(function(b){ return (b.innerText || '').trim().toLowerCase() === 'cancel'; });"
                    + "  var exp = bs.find(function(b){ return (b.innerText || '').trim().toLowerCase() === 'export'; });"
                    + "  if (cancel && exp) return [cancel, exp];"
                    + "  box = box.parentElement;"
                    + "}"
                    + "return null;";

    private WebElement pickerButton(int index) {
        Object found = withoutImplicitWait(() -> ((JavascriptExecutor) driver).executeScript(FIND_PICKER_BUTTONS));
        if (found instanceof List && ((List<?>) found).size() == 2 && ((List<?>) found).get(index) instanceof WebElement) {
            return (WebElement) ((List<?>) found).get(index);
        }
        return null;
    }

    /**
     * After a format is chosen the app opens a column picker ("Export as CSV", "48 of 48 columns selected",
     * Cancel / Export). Its Export button starts the download. Waits up to 8 seconds for the picker, then presses
     * Export (all columns stay selected). Returns true if Export was pressed.
     */
    public boolean confirmExportDialog() {
        if (!pollFor(8000, () -> pickerButton(1) != null)) {
            System.out.println("[trip monitoring] no column picker appeared after choosing the format. Buttons visible: "
                    + visibleButtons());
            return false;
        }
        WebElement export = pickerButton(1);
        System.out.println("[step] Export (in the column picker)");
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].scrollIntoView({block:'center'});", export);
        UiPacer.act(driver, export, "Click Export in the column picker");
        try {
            export.click();
        } catch (WebDriverException e) {
            js.executeScript("arguments[0].click();", export);
        }
        boolean closed = pollFor(8000, () -> pickerButton(1) == null);
        if (!closed) {
            System.out.println("[trip monitoring] the column picker is still open after Export - clicking it again");
            WebElement again = pickerButton(1);
            if (again != null) {
                js.executeScript("arguments[0].click();", again);
            }
        }
        return true;
    }

    /** Cancels the column picker if it is open (used to leave a clean screen after a failed export). */
    public void dismissExportDialog() {
        WebElement cancel = pickerButton(0);
        if (cancel != null) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", cancel);
            pollFor(3000, () -> pickerButton(0) == null);
        }
        closeExportMenu();
    }

    /** Closes an open export menu (Escape), if one is open. */
    public void closeExportMenu() {
        new Actions(driver).sendKeys(Keys.ESCAPE).perform();
        pause(300);
    }

    /** The count on the detail tab right now ("Showing a-b of N" and similar), without waiting; null if none. */
    public Integer countNowOnTab() {
        return readCountOnTab();
    }

    // ------------------------------------------------------------------ refresh countdown

    /** Seconds left on "Refresh In: mm:ss", or -1 if it is not showing. */
    public int refreshSecondsLeft() {
        Matcher m = REFRESH.matcher(driver.findElement(By.tagName("body")).getText());
        return m.find() ? Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2)) : -1;
    }
}