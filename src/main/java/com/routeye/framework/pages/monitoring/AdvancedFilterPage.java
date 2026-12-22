package com.routeye.framework.pages.monitoring;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementNotInteractableException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Monitoring -> funnel button -> the Advanced Filter panel.
 *
 * Every filter in the panel follows the same pattern, so tests read like the steps a user
 * takes: openFilter(), pick something, save(). Afterwards openFilter() again and clear().
 *
 * Locators use visible text, the "Filter by ..." headings and class fragments from the page,
 * never generated ids. Each method scrolls its target into view first, because the panel is long.
 *
 * Nothing in here waits on a fixed implicit-wait timeout for "is it there?" questions: those
 * checks run with the implicit wait switched off, so a missing element costs milliseconds.
 */
public class AdvancedFilterPage extends BasePage {

    // ------------------------------------------------------------------ headings (as shown on the page)

    public static final String CONNECTIVITY = "Filter by connectivity status";
    public static final String SPEED = "Filter by speed";
    public static final String MOTION = "Filter by motion status";
    public static final String LOCK = "Filter by lock status";
    public static final String GPS = "Filter by GPS status";
    public static final String VEHICLE_TYPE = "Filter by vehicle type";
    public static final String DEVICE_TYPE = "Filter by device type";
    public static final String DEVICE_MODEL = "Filter by device model type";
    public static final String BATTERY = "Filter by battery level";

    // ------------------------------------------------------------------ fixed locators

    private static final String DATE_PLACEHOLDER = "dd/mm/yyyy, --:--";

    private final By funnelButton = By.xpath(
            "//button[.//*[local-name()='svg' and contains(@class,'lucide-funnel')]]");
    private final By saveButton = By.xpath("//button[normalize-space()='Save']");
    private final By okButton = By.xpath("//button[normalize-space()='OK']");
    private final By searchOptionsInput = By.xpath("//input[@placeholder='Search options...']");

    // Speed has no max on its input, battery has max=100
    private final By speedInput = By.xpath("//input[@type='number'][not(@max)]");
    private final By batteryInput = By.xpath("//input[@type='number'][@max='100']");

    private static final long POLL_MILLIS = 200;

    public AdvancedFilterPage(WebDriver driver) {
        super(driver);
    }

    // ------------------------------------------------------------------ open / save / clear

    /** True if the filter panel is open (its Save button is showing). */
    public boolean isFilterOpen() {
        return isShown(saveButton);
    }

    /** Opens the Advanced Filter panel. Does nothing if it is already open. */
    public AdvancedFilterPage openFilter() {
        if (isFilterOpen()) {
            pause(300); // a panel that is still closing shows Save for a moment - look again
            if (isFilterOpen()) {
                return this;
            }
        }
        clickOn(funnelButton, "Advanced Filter (funnel) button");
        if (!waitFor(10, () -> isShown(saveButton))) {
            throw new IllegalStateException("Advanced Filter panel did not open (no Save button showing)");
        }
        return this;
    }

    /** Clicks Save and waits for the panel to close and the list to refresh. */
    public AdvancedFilterPage save() {
        clickOn(saveButton, "Save");
        // The panel normally closes on Save. If it stays open in some build, carry on after a few seconds.
        waitFor(5, () -> !isShown(saveButton));
        waitUntilPageIdle();
        UiPacer.result(driver, "Filter saved - list refreshed");
        return this;
    }

    /**
     * Removes every filter that has a value, WITHOUT saving or closing the panel: the panel stays
     * open so the next filter can be set straight away and a single Save applies it.
     *
     * Each section has its own "Clear" link: red when the section has a value, grey when it is empty.
     * Only the RED ones are clicked (judged by their real on-screen colour); grey ones are left alone.
     * The sub-account X is separate: use clearSubAccount().
     */
    public AdvancedFilterPage clearAllSections() {
        openFilter();
        UiPacer.note(driver, "Clear any filter left from before (red Clear links)");
        int total = 0;
        for (int pass = 0; pass < 5; pass++) {
            Object clicked = ((JavascriptExecutor) driver).executeScript(
                    "var n = 0;"
                            + "Array.from(document.querySelectorAll('button')).forEach(function(b){"
                            + "if (b.textContent.trim() !== 'Clear' || b.offsetParent === null) return;"
                            + "var m = getComputedStyle(b).color.match(/\\d+(\\.\\d+)?/g); if (!m) return;"
                            + "var r = +m[0], g = +m[1], bl = +m[2];"
                            + "if (r >= 170 && g <= 120 && bl <= 120) { b.scrollIntoView({block:'center'}); b.click(); n++; }"
                            + "}); return n;");
            int n = clicked instanceof Number ? ((Number) clicked).intValue() : 0;
            if (n == 0) {
                break;
            }
            total += n;
            pause(400);
        }
        System.out.println("[filter-ui] cleared " + total + " filter section(s)");
        return this;
    }

    /** Clears every filter and applies the empty filter (clear, then Save). Used for the final reset. */
    public AdvancedFilterPage clear() {
        clearAllSections();
        save();
        return this;
    }

    /** Closes the panel without saving (Escape). Used when recovering from a failed step. */
    public void closeWithoutSaving() {
        if (isFilterOpen()) {
            driver.findElement(By.tagName("body")).sendKeys(Keys.ESCAPE);
            waitFor(3, () -> !isShown(saveButton));
        }
    }

    // ------------------------------------------------------------------ sub account

    /** Opens the sub-account dropdown, searches for the name and picks it. */
    public AdvancedFilterPage selectSubAccount(String name) {
        By trigger = By.xpath("//span[contains(@class,'text-text-muted')]"
                + "[normalize-space()='Search sub-account...']");
        clickOn(trigger, "sub-account dropdown");
        typeInto(searchOptionsInput, "sub-account search", name);
        By option = By.xpath("//span[contains(@class,'truncate')][normalize-space()='" + name + "']");
        clickOn(option, "sub-account option '" + name + "'");
        return this;
    }

    /** True if this sub-account is shown as selected in the panel. */
    public boolean isSubAccountSelected(String name) {
        return isShown(selectedSubAccountValue(name));
    }

    /**
     * Clicks the small X next to the selected sub-account to remove it, then checks that the
     * sub-account really is gone. The panel stays open (nothing is saved).
     *
     * The X is found with a script: it starts at the selected value and looks outwards for the nearest
     * button that LOOKS like an X (the lucide "x" icon, or an icon-only button drawn with two strokes).
     * The old version only accepted an icon drawn with an SVG <line>; the app's current icon set draws
     * the X with <path>, so the button was never found. The search stops before it would reach a
     * container holding more than one "Filter by ..." section, so it can never pick up the panel's own
     * close button by mistake.
     */
    public AdvancedFilterPage clearSubAccount(String name) {
        openFilter();
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int attempt = 1; attempt <= 2; attempt++) {
            WebElement x = null;
            long end = System.currentTimeMillis() + 8000;
            do {
                Object found = js.executeScript(FIND_SUB_ACCOUNT_X, name);
                if (found instanceof WebElement) {
                    x = (WebElement) found;
                    break;
                }
                pause(300);
            } while (System.currentTimeMillis() < end);
            if (x == null) {
                throw new IllegalStateException("Not found on the page: sub-account X (clear) button next to '"
                        + name + "' (selected value showing: " + isSubAccountSelected(name) + ")");
            }
            try {
                js.executeScript("arguments[0].scrollIntoView({block:'center'});", x);
                UiPacer.act(driver, x, "Click the X next to sub-account '" + name + "' to remove it");
                try {
                    x.click();
                } catch (WebDriverException e) {
                    // the X can be hover-only / re-rendered: a JavaScript click reaches it anyway
                    js.executeScript("arguments[0].click();", x);
                }
            } catch (StaleElementReferenceException e) {
                continue; // re-rendered between finding and clicking - find it again
            }
            if (waitFor(5, () -> !isSubAccountSelected(name))) {
                return this;
            }
        }
        throw new IllegalStateException("Clicked the X next to sub-account '" + name
                + "' but it is still selected in the filter panel");
    }

    // Returns the X button element (not clicked), or null. See clearSubAccount for the rules.
    private static final String FIND_SUB_ACCOUNT_X =
            "var name = arguments[0];"
                    + "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "function xScore(b){"
                    + "  var svg = b.querySelector('svg'); if (!svg) return 0;"
                    + "  var hint = (svg.getAttribute('class') || '') + ' ' + (b.getAttribute('aria-label') || '') + ' ' + (b.title || '');"
                    + "  if (/lucide-x|x-circle|circle-x|close|clear|remove/i.test(hint)) return 3;"
                    + "  if (b.textContent.trim() === '' && (svg.querySelector('line') || svg.querySelectorAll('path').length === 2)) return 2;"
                    + "  return 0; }"
                    + "var spans = Array.from(document.querySelectorAll('span')).filter(function(s){"
                    + "  return s.textContent.trim() === name && /whitespace-nowrap/.test(s.className) && vis(s); });"
                    + "for (var i = 0; i < spans.length; i++) {"
                    + "  var el = spans[i].parentElement;"
                    + "  for (var d = 0; d < 6 && el; d++, el = el.parentElement) {"
                    + "    if ((el.textContent.match(/Filter by/g) || []).length > 1) break;"
                    + "    var best = null, bestScore = 0;"
                    + "    Array.from(el.querySelectorAll('button')).forEach(function(b){"
                    + "      if (b.contains(spans[i])) return;"
                    + "      var sc = xScore(b); if (sc > bestScore) { best = b; bestScore = sc; } });"
                    + "    if (best) return best;"
                    + "  }"
                    + "}"
                    + "return null;";

    private String selectedSubAccountValueXPath(String name) {
        return "//span[contains(@class,'whitespace-nowrap')][contains(@style,'max-width')]"
                + "[normalize-space()='" + name + "']";
    }

    private By selectedSubAccountValue(String name) {
        return By.xpath(selectedSubAccountValueXPath(name));
    }

    // ------------------------------------------------------------------ connectivity status (Online / Offline + date)

    /** Clicks the Online / Offline tab in "Filter by connectivity status". Online is the default tab. */
    public AdvancedFilterPage chooseConnectivity(String tab) {
        clickOn(By.xpath("//button[normalize-space()='" + tab + "']"), "connectivity tab '" + tab + "'");
        return this;
    }

    // ------------------------------------------------------------------ date picker (connectivity + motion)

    /**
     * Opens the date field under the given heading, picks the day that was {@code daysAgo}
     * days before today in the calendar, and clicks OK. If that day falls in an earlier month
     * (e.g. today is the 3rd), the calendar is moved back first.
     */
    public AdvancedFilterPage pickDateDaysAgo(String heading, int daysAgo) {
        LocalDate target = LocalDate.now().minusDays(daysAgo);

        By field = By.xpath("(" + label(heading) + ")[1]/following::span[contains(@class,'truncate')]"
                + "[normalize-space()='" + DATE_PLACEHOLDER + "'][1]");
        By fieldAnywhere = By.xpath("//span[contains(@class,'truncate')]"
                + "[normalize-space()='" + DATE_PLACEHOLDER + "']");
        clickOn(isShown(field) ? field : fieldAnywhere, "date field under '" + heading + "'");

        if (!waitFor(10, () -> isShown(okButton))) {
            throw new IllegalStateException("Calendar did not open after clicking the date field");
        }
        UiPacer.note(driver, "Calendar: pick " + target + " (" + daysAgo + " days ago)");
        moveCalendarToMonth(target);
        clickCalendarDay(target.getDayOfMonth());
        clickOn(okButton, "calendar OK");
        if (!waitFor(5, () -> !isShown(okButton))) {
            throw new IllegalStateException("Calendar did not close after clicking OK");
        }
        return this;
    }

    // Finds the calendar: climbs from the visible OK button until the container holds a day grid.
    private static final String FIND_CALENDAR_ROOT =
            "var ok = Array.from(document.querySelectorAll('button')).filter(function(b){"
                    + "return b.textContent.trim()==='OK' && b.offsetParent!==null;}).pop();"
                    + "if(!ok) return null;"
                    + "function nums(r){return Array.from(r.querySelectorAll('*')).filter(function(e){"
                    + "return e.children.length===0 && /^\\d{1,2}$/.test(e.textContent.trim()) && e.offsetParent!==null;});}"
                    + "var root = ok.parentElement;"
                    + "while(root && nums(root).length < 28) root = root.parentElement;"
                    + "if(!root) return null;";

    private void moveCalendarToMonth(LocalDate target) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int i = 0; i < 24; i++) {
            @SuppressWarnings("unchecked")
            List<? extends Number> shown = (List<? extends Number>) js.executeScript(FIND_CALENDAR_ROOT
                    + "var m = root.innerText.match(/(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?,?\\s+(\\d{4})/i);"
                    + "if(!m) return null;"
                    + "var names=['jan','feb','mar','apr','may','jun','jul','aug','sep','oct','nov','dec'];"
                    + "return [names.indexOf(m[1].toLowerCase()), parseInt(m[2],10)];");
            if (shown == null) {
                return; // no month heading we can read - assume the calendar opens on the current month
            }
            int shownMonths = shown.get(1).intValue() * 12 + shown.get(0).intValue();
            int targetMonths = target.getYear() * 12 + (target.getMonthValue() - 1);
            if (shownMonths == targetMonths) {
                return;
            }
            String arrow = shownMonths > targetMonths ? "lucide-chevron-left" : "lucide-chevron-right";
            Object clicked = js.executeScript(FIND_CALENDAR_ROOT
                    + "var svg = root.querySelector('svg." + arrow + "');"
                    + "var b = svg ? svg.closest('button') : null;"
                    + "if(!b) return false; b.click(); return true;");
            if (!Boolean.TRUE.equals(clicked)) {
                throw new IllegalStateException("Calendar needs to move to " + target.getMonth()
                        + " " + target.getYear() + " but no previous/next month arrow was found");
            }
            pause(300);
        }
    }

    private void clickCalendarDay(int day) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        Object cell = js.executeScript(FIND_CALENDAR_ROOT
                + "var day = arguments[0];"
                + "var cells = nums(root).filter(function(e){return parseInt(e.textContent.trim(),10)===day;});"
                // keep only cells that sit in a 7-column week row / 28-42 cell grid (not a time column)
                + "function inGrid(e){var el=e; for(var i=0;i<4 && el && el.parentElement;i++){"
                + "var n=el.parentElement.children.length; if(n===7 || (n>=28 && n<=42)) return true; el=el.parentElement;}"
                + "return false;}"
                + "var grid = cells.filter(inGrid); if(grid.length) cells = grid;"
                + "function off(e){var b=e.closest('button')||e;"
                + "return b.disabled || b.getAttribute('aria-disabled')==='true' || /disabled/.test(b.className||'');}"
                + "var live = cells.filter(function(e){return !off(e);}); if(live.length) cells = live;"
                + "if(!cells.length) return null;"
                // days 1-7 can repeat at the end of the grid (next month), days 22+ at the start (previous month)
                + "var pick = day >= 22 ? cells[cells.length-1] : cells[0];"
                + "return pick.closest('button') || pick;", day);
        if (!(cell instanceof WebElement)) {
            throw new IllegalStateException("Could not find day " + day + " in the calendar");
        }
        WebElement element = (WebElement) cell;
        js.executeScript("arguments[0].scrollIntoView({block:'center'});", element);
        try {
            element.click();
        } catch (ElementNotInteractableException | StaleElementReferenceException e) {
            js.executeScript("arguments[0].click();", element);
        }
    }

    // ------------------------------------------------------------------ speed

    /** Clicks "Less than" / "Greater than" / "Equal to" under Filter by speed. */
    public AdvancedFilterPage chooseSpeedMode(String mode) {
        clickOn(By.xpath("//button[contains(@class,'capitalize')][normalize-space()='" + mode + "']"),
                "speed tab '" + mode + "'");
        return this;
    }

    public AdvancedFilterPage typeSpeed(String value) {
        typeInto(speedInput, "speed value", value);
        return this;
    }

    // ------------------------------------------------------------------ motion status

    /** Clicks Stopped / Motion / Idle under Filter by motion status. */
    public AdvancedFilterPage chooseMotion(String status) {
        clickOn(By.xpath("//button[normalize-space()='" + status + "']"), "motion tab '" + status + "'");
        return this;
    }

    // ------------------------------------------------------------------ GPS status

    /** Clicks Fixed / Not Fixed under Filter by GPS status. */
    public AdvancedFilterPage chooseGps(String status) {
        clickOn(By.xpath("//button[normalize-space()='" + status + "']"), "GPS button '" + status + "'");
        return this;
    }

    // ------------------------------------------------------------------ battery

    /** Clicks "Less than" / "Greater than" / "Equal to" under Filter by battery level. */
    public AdvancedFilterPage chooseBatteryMode(String mode) {
        clickOn(By.xpath("//button[contains(@class,'break-words')][normalize-space()='" + mode + "']"),
                "battery tab '" + mode + "'");
        return this;
    }

    public AdvancedFilterPage typeBattery(String value) {
        typeInto(batteryInput, "battery level", value);
        return this;
    }

    // ------------------------------------------------------------------ dropdowns (lock, vehicle type, device type, device model)

    /**
     * Opens the dropdown under a "Filter by ..." heading, optionally searches, and picks an option.
     *
     * @param heading     the heading shown above the dropdown
     * @param placeholder the grey text shown before anything is picked (null to skip)
     * @param search      text to type in "Search options..." (null for no search)
     * @param option      the option to click
     */
    public AdvancedFilterPage chooseFromDropdown(String heading, String placeholder, String search, String option) {
        // After a value was picked the placeholder is gone, so fall back to "first truncated text after the heading"
        By byHeading = By.xpath("(" + label(heading) + ")[1]/following::span[contains(@class,'truncate')][1]");
        By byPlaceholder = placeholder == null ? byHeading : By.xpath(
                "//span[contains(@class,'text-text-muted')][normalize-space()='" + placeholder + "']");
        clickOn(isShown(byPlaceholder) ? byPlaceholder : byHeading, "dropdown under '" + heading + "'");

        if (search != null) {
            typeInto(searchOptionsInput, "search in '" + heading + "'", search);
        }

        // Options are "flex-1 truncate" spans; the selected value in the trigger is a different span
        By strict = By.xpath("//span[contains(@class,'flex-1')][contains(@class,'truncate')]"
                + "[normalize-space()='" + option + "']");
        By loose = By.xpath("//span[contains(@class,'truncate')][normalize-space()='" + option + "']");
        waitFor(8, () -> isShown(strict) || isShown(loose));
        clickOn(isShown(strict) ? strict : loose, "option '" + option + "'");
        pause(300);
        return this;
    }

    // ------------------------------------------------------------------ helpers

    /** Leaf element whose text contains the given text, ignoring upper/lower case. */
    private static String label(String text) {
        return "//*[not(*)][contains(translate(normalize-space(.),"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'" + text.toLowerCase() + "')]";
    }

    /** True if at least one matching element is displayed (does not wait). */
    private boolean isShown(By by) {
        return firstShown(by) != null;
    }

    private WebElement firstShown(By by) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            for (WebElement element : driver.findElements(by)) {
                try {
                    if (element.isDisplayed()) {
                        return element;
                    }
                } catch (StaleElementReferenceException e) {
                    // re-rendered while we looked - ignore this one
                }
            }
            return null;
        } finally {
            driver.manage().timeouts().implicitlyWait(
                    Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
        }
    }

    /** Waits up to the given seconds for the element to be displayed; throws a clear error if it never is. */
    private WebElement waitShown(By by, String what, int seconds) {
        WebElement[] found = new WebElement[1];
        long started = System.nanoTime();
        waitFor(seconds, () -> (found[0] = firstShown(by)) != null);
        double waited = (System.nanoTime() - started) / 1_000_000_000.0;
        if (waited > 2.0) {
            System.out.printf("[filter-slow] waited %.1fs for: %s%n", waited, what);
        }
        if (found[0] == null) {
            throw new IllegalStateException("Not found on the page: " + what + "  [" + by + "]");
        }
        return found[0];
    }

    /** Scrolls to the element and clicks it. Retries if it re-renders or is briefly covered; last try uses JavaScript. */
    private void clickOn(By by, String what) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int attempt = 1; attempt <= 3; attempt++) {
            WebElement element = waitShown(by, what, 10);
            try {
                js.executeScript("arguments[0].scrollIntoView({block:'center', inline:'nearest'});", element);
                UiPacer.act(driver, element, "Click: " + what);
                element.click();
                return;
            } catch (ElementNotInteractableException | StaleElementReferenceException e) {
                if (attempt == 3) {
                    js.executeScript("arguments[0].click();", waitShown(by, what, 5));
                    return;
                }
                pause(400);
            }
        }
    }

    /** Clicks the box, selects what is in it and types the new text (works with React inputs). */
    private void typeInto(By by, String text) {
        typeInto(by, "input", text);
    }

    private void typeInto(By by, String what, String text) {
        WebElement box = waitShown(by, what, 10);
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", box);
        UiPacer.act(driver, box, "Type " + what + ": " + text);
        // focus() instead of click(): a unit label ("km/h", "%") sits on top of the number boxes
        ((JavascriptExecutor) driver).executeScript("arguments[0].focus();", box);
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(Keys.BACK_SPACE);
        box.sendKeys(text);
    }

    /** Waits until there is no full-screen loading layer, then a moment for the list to redraw. */
    private void waitUntilPageIdle() {
        waitFor(8, () -> {
            Object spinners = ((JavascriptExecutor) driver).executeScript(
                    "return document.querySelectorAll('.animate-spin').length;");
            return !(spinners instanceof Number) || ((Number) spinners).intValue() == 0;
        });
        pause(800);
    }

    /** Polls until the condition is true or the seconds run out. Returns whether it became true. */
    private boolean waitFor(int seconds, BooleanSupplier condition) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            try {
                if (condition.getAsBoolean()) {
                    return true;
                }
            } catch (StaleElementReferenceException e) {
                // try again
            }
            pause(POLL_MILLIS);
        } while (System.currentTimeMillis() < end);
        return false;
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}