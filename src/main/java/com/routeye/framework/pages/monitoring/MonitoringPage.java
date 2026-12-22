package com.routeye.framework.pages.monitoring;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.PageWaits;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementNotInteractableException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Monitoring (sidebar -> MONITORING): the status chips along the top, the
 * asset list on the left (search, download, cards, pagination), the map, and
 * the Asset Details panel that opens on the right when a card is selected.
 *
 * Input/button ids on this app are not stable, so locators use visible text,
 * roles, titles and tooltips instead. The list numbers are LIVE (devices go
 * online/offline while a test runs), so tests compare numbers with each
 * other and never with fixed values.
 */
public class MonitoringPage extends BasePage {

    // Chip names exactly as shown on the page
    public static final String ALL_DEVICES = "All Devices";
    public static final String ONLINE = "Online";
    public static final String OFFLINE = "Offline";
    public static final String MOTION = "Motion";
    public static final String HALT = "Halt";
    public static final String IDLE = "Idle";
    public static final String SEAL = "Seal";
    public static final String UNSEAL = "Unseal";

    // "1-10 of 35". The dash may be a hyphen, en dash or similar, and the spaces may be non-breaking.
    private static final Pattern PAGE_SUMMARY =
            Pattern.compile("(\\d+)\\s*[\u2010-\u2015\u2212\\-]\\s*(\\d+)\\s+of\\s+(\\d+)");

    // An asset card is the clickable rounded box that contains an "IMEI: ..." line
    private static final String CARD_XPATH =
            "//div[contains(@class,'cursor-pointer') and contains(@class,'rounded-xl')]"
                    + "[.//div[starts-with(normalize-space(),'IMEI:')]]";

    private final By searchInput = By.id("asset-search");
    private final By downloadButton = By.cssSelector("button[title='Download']");
    private final By assetCards = By.xpath(CARD_XPATH);

    private final By nextPageButton = By.xpath(
            "//button[.//*[contains(@class,'lucide-chevron-right')] and contains(@class,'w-9')]");
    private final By previousPageButton = By.xpath(
            "//button[.//*[contains(@class,'lucide-chevron-left')] and contains(@class,'w-9')]");

    private final By assetDetailsHeading = By.xpath("//*[normalize-space(text())='Asset Details']");
    private final By assetInfoTab = By.xpath("//*[normalize-space(text())='Asset Info']");
    private final By assetAlertsTab = By.xpath("//*[normalize-space(text())='Asset Alerts']");

    // The Live Tracking button lives INSIDE the Asset Details panel, below the asset's details, so it
    // only exists once an asset has been selected. Its markup:
    //   <button data-tooltip-id="live-tracking" data-tooltip-content="Live Tracking" ...>
    //       <span class="material-symbols-outlined ...">share_location</span></button>
    // Matched by tooltip id, tooltip text OR its icon, so a change to one of them does not break it.
    private final By liveTrackingButton = By.xpath("//button[@data-tooltip-id='live-tracking'"
            + " or @data-tooltip-content='Live Tracking'"
            + " or .//span[normalize-space()='share_location']]");
    // The right-hand panel that replaces Asset Details after Send Command is clicked
    private final By commandPanelHeading = By.xpath("//*[normalize-space(text())='Select a command to send']");
    private final By trackplayButton = By.cssSelector("button[data-tooltip-content='Trackplay']");
    private final By sendCommandButton = By.cssSelector("button[data-tooltip-content='Send Command']");

    public MonitoringPage(WebDriver driver) {
        super(driver);
    }

    // ------------------------------------------------------------------ opening

    /**
     * Opens the Monitoring page by its address (base.url + /monitoring) and waits until it is loaded.
     *
     * The login step clicks Submit and returns straight away, so first wait until the app has
     * left the login page. Going to /monitoring while the login is still in progress cancels
     * it and lands back on the login page. If the login never completes, say so clearly.
     */
    public MonitoringPage open() {
        boolean leftLoginPage = PageWaits.until(driver,
                () -> !getCurrentUrl().toLowerCase().contains("/auth/login"));
        if (!leftLoginPage) {
            throw new IllegalStateException("Login did not complete - still on the login page: "
                    + getCurrentUrl() + ". Check test.username / test.password, and whether the account is locked.");
        }
        driver.get(ConfigReader.get("base.url") + "/monitoring");
        return waitUntilLoaded();
    }

    /**
     * Like open(), but does NOT reload the page when it is already on Monitoring and only the
     * search text or the selected chip need resetting: it clears the search box and goes back to
     * All Devices. It still falls back to open() (a reload) if the page is not Monitoring, an
     * Asset Details panel is open, or the list is not on its first page.
     */
    public MonitoringPage openWithoutReloading() {
        // Every check here is instant (existsNow). With the old driver.findElements(...) a PANEL THAT IS
        // NOT OPEN made this method sit for the whole 20 second implicit wait before answering "closed".
        boolean cleanEnough = getCurrentUrl().toLowerCase().contains("/monitoring")
                && existsNow(chip(ALL_DEVICES))
                && !isSidePanelOpen();
        int[] summary = cleanEnough ? paginationSummary() : null;
        if (!cleanEnough || (summary != null && summary[0] != 1)) {
            return open();
        }
        String typed = waitUtils.waitForVisible(searchInput).getAttribute("value");
        if (typed != null && !typed.isEmpty()) {
            search("");
        }
        if (!isChipSelected(ALL_DEVICES)) {
            selectChip(ALL_DEVICES);
        }
        waitUntilLoaded();
        Integer all = chipCount(ALL_DEVICES);
        if (all != null) {
            waitUntilListTotalIs(all);
        }
        return this;
    }

    /** Waits for the All Devices count and the first asset card, then for any full-screen layer to go. */
    public MonitoringPage waitUntilLoaded() {
        waitUtils.waitForVisible(chipCountLocator(ALL_DEVICES));
        waitUtils.waitForVisible(assetCards);
        PageWaits.until(driver, () -> !isOverlayShowing());
        return this;
    }

    /** True if the Asset Details panel or the Send Command panel is open on the right. Instant. */
    public boolean isSidePanelOpen() {
        return isShownNow(assetDetailsHeading) || isShownNow(commandPanelHeading);
    }

    /** True if the Asset Details panel is open (an asset is selected). Instant. */
    public boolean isAssetDetailsOpen() {
        return isShownNow(assetDetailsHeading);
    }

    /** True if a full-screen popup / loading layer (a fixed, inset-0, z-50 box) is on the page. */
    private boolean isOverlayShowing() {
        Object count = ((JavascriptExecutor) driver).executeScript(
                "return document.querySelectorAll('div.fixed.inset-0.z-50').length;");
        return count instanceof Number && ((Number) count).intValue() > 0;
    }

    /** True if we are on the Monitoring page (URL and chips). */
    public boolean isOpen() {
        return PageWaits.urlContains(driver, "/monitoring")
                && PageWaits.until(driver, () -> isShownNow(chip(ALL_DEVICES)));
    }

    /** Browser Back, then waits for Monitoring to load again. */
    public MonitoringPage goBack() {
        driver.navigate().back();
        return waitUntilLoaded();
    }

    // ------------------------------------------------------------------ status chips

    private By chip(String name) {
        return By.xpath("//div[@role='tab'][.//span[normalize-space()='" + name + "']]");
    }

    /** The little count badge inside a chip (Motion and Idle have none). */
    private By chipCountLocator(String name) {
        return By.xpath("//div[@role='tab'][.//span[normalize-space()='" + name + "']]//span[2]");
    }

    /** The number shown on a chip, or null if the chip shows no number. */
    public Integer chipCount(String name) {
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                List<WebElement> badges = withoutImplicitWait(() -> driver.findElements(chipCountLocator(name)));
                if (badges.isEmpty()) {
                    return null;
                }
                String digits = badges.get(0).getText().replaceAll("[^0-9]", "");
                return digits.isEmpty() ? null : Integer.valueOf(digits);
            } catch (StaleElementReferenceException e) {
                // chip re-rendered while we read it - read again
            }
        }
        return null;
    }

    /** Clicks a chip and waits until it is the selected one. */
    public boolean selectChip(String name) {
        clickChip(name);
        boolean selected = PageWaits.until(driver, () -> isChipSelected(name));
        UiPacer.result(driver, name + " chip selected - list refreshed");
        return selected;
    }

    /**
     * Clicks a chip the way a user would: scrolls it into view, waits for anything
     * covering it (such as a loading overlay) to go away, then clicks. If the page
     * re-renders or still blocks the click, it tries again, and on the last attempt
     * clicks through JavaScript.
     */
    private void clickChip(String name) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement element = waitUtils.waitForVisible(chip(name));
                js.executeScript("arguments[0].scrollIntoView({block: 'nearest', inline: 'center'});", element);
                PageWaits.until(driver, () -> isOnTop(element));
                UiPacer.act(driver, element, "Click status chip: " + name);
                element.click();
                return;
            } catch (StaleElementReferenceException | ElementNotInteractableException e) {
                // (ElementNotInteractableException also covers "click intercepted" by an overlay)
                if (attempt == 3) {
                    js.executeScript("arguments[0].click();", waitUtils.waitForVisible(chip(name)));
                }
            }
        }
    }

    /** True if nothing is covering the middle of the element (it is the topmost thing there). */
    private boolean isOnTop(WebElement element) {
        Object result = ((JavascriptExecutor) driver).executeScript(
                "var r = arguments[0].getBoundingClientRect();"
                        + "var top = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2);"
                        + "return top === arguments[0] || arguments[0].contains(top);", element);
        return Boolean.TRUE.equals(result);
    }

    public boolean isChipSelected(String name) {
        List<WebElement> found = withoutImplicitWait(() -> driver.findElements(chip(name)));
        return !found.isEmpty() && "true".equals(found.get(0).getAttribute("aria-selected"));
    }

    // ------------------------------------------------------------------ search

    /** Types into "Search for assets" like a user would (select all, then type). Empty text clears it. */
    public void search(String term) {
        WebElement box = waitUtils.waitForVisible(searchInput);
        UiPacer.act(driver, box, term.isEmpty() ? "Clear the search box" : "Search for assets: " + term);
        box.click();
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"));
        box.sendKeys(term.isEmpty() ? Keys.BACK_SPACE : term);
    }

    // ------------------------------------------------------------------ asset cards

    /** IMEIs of the cards currently on the page, top to bottom. */
    public List<String> cardImeis() {
        List<String> imeis = new ArrayList<>();
        // instant look: with no cards on screen (a search that matches nothing) a normal findElements would sit
        // out the whole 20 second implicit wait just to answer "none"
        for (WebElement card : withoutImplicitWait(() -> driver.findElements(assetCards))) {
            try {
                String line = card.findElement(
                        By.xpath(".//div[starts-with(normalize-space(),'IMEI:')]")).getText();
                imeis.add(line.replace("IMEI:", "").trim());
            } catch (StaleElementReferenceException | NoSuchElementException e) {
                // card re-rendered while we read it - skip it
            }
        }
        return imeis;
    }

    public boolean waitUntilCardsContain(String imei) {
        return PageWaits.until(driver, () -> cardImeis().contains(imei));
    }

    /** Waits until the list shows no asset cards at all (a search that matches nothing). */
    public boolean waitUntilNoCards() {
        return PageWaits.until(driver, () -> cardImeis().isEmpty());
    }

    public boolean waitUntilCardsExclude(String imei) {
        return PageWaits.until(driver, () -> !cardImeis().contains(imei));
    }

    private String cardXPath(String imei) {
        return CARD_XPATH + "[.//div[normalize-space()='IMEI: " + imei + "']]";
    }

    /** Clicks the card with this IMEI and waits for the Asset Details panel. */
    public MonitoringPage selectAsset(String imei) {
        clickStep(By.xpath(cardXPath(imei)), "Select asset card, IMEI " + imei);
        waitUtils.waitForVisible(assetDetailsHeading);
        UiPacer.result(driver, "Asset Details opened for " + imei);
        return this;
    }

    /** True if that card is highlighted as the selected one. */
    public boolean isAssetCardSelected(String imei) {
        return PageWaits.until(driver, () -> !driver.findElements(
                By.xpath(cardXPath(imei) + "[contains(@class,'ring-2')]")).isEmpty());
    }

    // ------------------------------------------------------------------ pagination

    /**
     * {from, to, total} from the "1-10 of 35" text, or null if it isn't showing.
     * Read from the visible text of the whole page: the page builds that line from
     * several pieces, so no single element holds it.
     */
    public int[] paginationSummary() {
        String pageText = driver.findElement(By.tagName("body")).getText().replace('\u00A0', ' ');
        Matcher matcher = PAGE_SUMMARY.matcher(pageText);
        if (matcher.find()) {
            return new int[]{Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3))};
        }
        return null;
    }

    /** The total in "1-10 of 35", or -1 if it isn't showing. */
    public int listTotal() {
        int[] summary = paginationSummary();
        return summary == null ? -1 : summary[2];
    }

    public boolean waitUntilListTotalIs(int total) {
        return PageWaits.until(driver, () -> listTotal() == total);
    }

    public boolean waitUntilPageStartsAt(int firstRow) {
        return PageWaits.until(driver, () -> {
            int[] summary = paginationSummary();
            return summary != null && summary[0] == firstRow;
        });
    }

    public void goToNextPage() {
        clickStep(nextPageButton, "Go to the next page of assets");
        UiPacer.result(driver, "Next page showing");
    }

    public void goToPreviousPage() {
        clickStep(previousPageButton, "Go to the previous page of assets");
        UiPacer.result(driver, "Previous page showing");
    }

    public boolean isPreviousPageEnabled() {
        return waitUtils.waitForVisible(previousPageButton).isEnabled();
    }

    // ------------------------------------------------------------------ download

    /** Opens the download menu and clicks the format: "CSV", "XLSX" or "PDF". */
    public void export(String format) {
        clickStep(downloadButton, "Open the Download menu");
        clickStep(By.xpath("//button[normalize-space()='" + format + "']"), "Download as " + format);
    }

    // ------------------------------------------------------------------ Asset Details panel

    private By visibleText(String text) {
        return By.xpath("//*[normalize-space(text())='" + text + "']");
    }

    /** True if an element showing exactly this text is visible. */
    public boolean isTextShown(String text) {
        return PageWaits.until(driver, () -> isShownNow(visibleText(text)));
    }

    /** True if nothing showing exactly this text is visible (waits for it to go). */
    public boolean isTextHidden(String text) {
        // waitForInvisible used to cost the full 20 second implicit wait every time the text WAS gone
        return PageWaits.until(driver, () -> !isShownNow(visibleText(text)));
    }

    /** Waits until at least this many elements on the page show exactly this text. */
    public boolean waitUntilTextShownAtLeast(String text, int times) {
        return PageWaits.until(driver, () -> driver.findElements(visibleText(text)).size() >= times);
    }

    public void openAssetAlertsTab() {
        clickStep(assetAlertsTab, "Open the Asset Alerts tab");
    }

    public void openAssetInfoTab() {
        clickStep(assetInfoTab, "Open the Asset Info tab");
    }

    /**
     * True if the Live Tracking button is on screen right now. It is part of the Asset Details
     * panel, so this is false until an asset has been selected.
     */
    public boolean isLiveTrackingButtonShown() {
        return isShownNow(liveTrackingButton);
    }

    /** Waits (up to explicit.wait) for the Live Tracking button to appear in the Asset Details panel. */
    public boolean waitUntilLiveTrackingButtonShown() {
        return PageWaits.until(driver, this::isLiveTrackingButtonShown);
    }

    /**
     * Live Tracking button: redirects to the live tracking module.
     *
     * The button is inside the Asset Details panel (below the asset's details), so an asset must
     * be selected first. If none is, this says so instead of failing with a vague "not found".
     * The panel is longer than the screen, so the button is scrolled into view before the click.
     */
    public void openLiveTracking() {
        if (!waitUntilLiveTrackingButtonShown()) {
            throw new IllegalStateException("The Live Tracking button is not on screen. It is inside the "
                    + "Asset Details panel, which only opens after an asset is selected "
                    + "(Asset Details open: " + isAssetDetailsOpen() + ", page: " + getCurrentUrl() + ")");
        }
        clickStep(liveTrackingButton, "Click Live Tracking (in Asset Details)");
    }

    /** True once the browser has left the Monitoring page. */
    public boolean hasLeftMonitoring() {
        return PageWaits.until(driver, () -> !getCurrentUrl().toLowerCase().contains("/monitoring"));
    }

    /** Trackplay button: redirects to Trackplay, pre-searched for the selected asset. */
    public TrackplayPage openTrackplay() {
        clickStep(trackplayButton, "Click Trackplay (in Asset Details)");
        return new TrackplayPage(driver);
    }

    /** Send Command button: opens the command page for the selected asset. */
    public CommandPage openSendCommand() {
        clickStep(sendCommandButton, "Click Send Command (in Asset Details)");
        return new CommandPage(driver);
    }

    // ------------------------------------------------------------------ bell (notifications)

    // The bell icon in the top bar: a feather "bell" drawn with two paths.
    private final By bellIcon = By.xpath("//*[name()='svg'][*[name()='path'"
            + " and @d='M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9']]");
    private boolean notificationsOpen = false;
    private List<String> lastNotifications = new ArrayList<>();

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

    /** The lines in "after" that are not in "before" (each line in "before" cancels one in "after"). */
    public static List<String> newLines(List<String> before, List<String> after) {
        List<String> fresh = new ArrayList<>(after);
        for (String line : before) {
            fresh.remove(line);
        }
        return fresh;
    }

    /**
     * The bell in the TOP BAR. The left menu's ALERTS item is drawn with the very same bell icon, and it comes
     * first on the page, so "the first bell" is the menu item - clicking it opens the Alerts module. The menu is
     * at the far left and the top-bar bell at the right, so the right-most displayed bell is the one wanted.
     */
    private WebElement displayedBell() {
        return withoutImplicitWait(() -> {
            JavascriptExecutor js = (JavascriptExecutor) driver;
            WebElement best = null;
            double bestLeft = -1;
            for (WebElement icon : driver.findElements(bellIcon)) {
                try {
                    if (!icon.isDisplayed()) {
                        continue;
                    }
                    Object left = js.executeScript("return arguments[0].getBoundingClientRect().left;", icon);
                    double x = left instanceof Number ? ((Number) left).doubleValue() : 0;
                    if (best == null || x > bestLeft) {
                        best = icon;
                        bestLeft = x;
                    }
                } catch (StaleElementReferenceException e) {
                    // re-rendered while we looked - ignore this one
                }
            }
            return best;
        });
    }

    private void clickBell(String what) {
        PageWaits.until(driver, () -> displayedBell() != null);
        WebElement icon = displayedBell();
        if (icon == null) {
            throw new IllegalStateException("The bell (notification) icon is not on screen: " + getCurrentUrl());
        }
        JavascriptExecutor js = (JavascriptExecutor) driver;
        Object holder = js.executeScript(
                "return arguments[0].closest('button,[role=button],a') || arguments[0].parentElement;", icon);
        UiPacer.act(driver, holder instanceof WebElement ? (WebElement) holder : icon, what);
        try {
            icon.click();
        } catch (WebDriverException e) {
            // an SVG has no .click(): send the click event to it, so it reaches the button around it
            js.executeScript("arguments[0].dispatchEvent(new MouseEvent('click',"
                    + "{bubbles:true,cancelable:true,view:window}));", icon);
        }
        pause(400);
        if (!getCurrentUrl().toLowerCase().contains("/monitoring")) {
            throw new IllegalStateException("Clicking the bell left Monitoring and opened " + getCurrentUrl()
                    + " - the wrong icon was clicked. The notification list should open on the Monitoring page.");
        }
    }

    /**
     * Clicks the bell and returns the lines its notification list shows (the lines that were not on the page
     * before the click). Waits up to 6 seconds for the list to appear; an empty list is returned if it shows nothing.
     */
    public List<String> openNotifications() {
        List<String> closed = pageLines();
        clickBell("Click the bell icon (notifications)");
        notificationsOpen = true;
        long end = System.currentTimeMillis() + 6000;
        List<String> panel = new ArrayList<>();
        do {
            panel = newLines(closed, pageLines());
            if (!panel.isEmpty()) {
                break;
            }
            pause(300);
        } while (System.currentTimeMillis() < end);
        lastNotifications = panel;
        UiPacer.result(driver, panel.isEmpty() ? "The bell shows no notifications"
                : "The bell shows " + panel.size() + " line(s) of notifications");
        return panel;
    }

    /** Closes the notification list again: clicks the bell, and presses Escape if it is still showing. */
    public void closeNotifications() {
        if (!notificationsOpen) {
            return;
        }
        notificationsOpen = false;
        clickBell("Close the notifications (click the bell again)");
        pause(600);
        if (!lastNotifications.isEmpty() && pageLines().containsAll(lastNotifications)) {
            driver.findElement(By.tagName("body")).sendKeys(Keys.ESCAPE);
            pause(400);
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}