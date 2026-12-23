package com.routeye.framework.pages.monitoring;

import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.PageWaits;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.util.ArrayList;
import java.util.List;

/**
 * Trackplay,a  as reached from the Monitoring Asset Details panel. It opens
 * already searched for the IMEI of the asset you came from, and has a Back
 * button that returns to Monitoring.
 */
public class TrackplayPage extends BasePage {

    private final By backButton = By.xpath("//button[normalize-space()='Back']");

    public TrackplayPage(WebDriver driver) {
        super(driver);
    }

    /** True once the URL is the Trackplay module (written "trackplay" or "track-play"). */
    public boolean isOpen() {
        return PageWaits.until(driver, () -> getCurrentUrl().toLowerCase().matches(".*track-?play.*"));
    }

    /** True if the IMEI is in a search box (as its value) or shown as text on the page. */
    public boolean isSearchingFor(String imei) {
        return PageWaits.until(driver, () -> anyInputHolds(imei) || textShows(imei));
    }

    /** What is currently typed in the page's input boxes (to see what Trackplay pre-filled). */
    public List<String> inputValues() {
        List<String> values = new ArrayList<>();
        for (WebElement input : withoutImplicitWait(() -> driver.findElements(By.tagName("input")))) {
            try {
                String value = input.getAttribute("value");
                if (value != null && !value.isEmpty()) {
                    values.add(value);
                }
            } catch (StaleElementReferenceException e) {
                // re-rendered while we read it - skip this one
            }
        }
        return values;
    }

    private boolean anyInputHolds(String imei) {
        for (WebElement input : withoutImplicitWait(() -> driver.findElements(By.tagName("input")))) {
            try {
                String value = input.getAttribute("value");
                if (value != null && value.contains(imei)) {
                    return true;
                }
            } catch (StaleElementReferenceException e) {
                // re-rendered while we read it - ignore this one
            }
        }
        return false;
    }

    private boolean textShows(String imei) {
        // instant look: while Trackplay is still filling in the IMEI this finds nothing, and a normal
        // findElements would then sit out the whole 20 second implicit wait on every poll
        return existsNow(By.xpath("//*[contains(normalize-space(text()),'" + imei + "')]"));
    }

    /** Waits up to the given seconds for the IMEI to appear in a search box or on the page. */
    public boolean waitUntilSearchingFor(String imei, int seconds) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            if (anyInputHolds(imei) || textShows(imei)) {
                return true;
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        } while (System.currentTimeMillis() < end);
        return false;
    }

    /** Clicks the "Load Track" button. */
    public void loadTrack() {
        clickStep(By.xpath("//button[contains(translate(normalize-space(.),"
                + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'load track')]"),
                "Click Load Track");
    }

    public void clickBack() {
        clickStep(backButton, "Click Back (return to Monitoring)");
    }
}