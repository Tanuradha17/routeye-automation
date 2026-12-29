package com.routeye.framework.utils;

import com.routeye.framework.config.ConfigReader;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.util.List;

/**
 * Closes pop-ups that get in the way of the tests - today the festive "2027 is almost here!" box.
 * The year changes every December, the words "is almost here" do not, so that is what it looks for.
 *
 * It never fails a test: no pop-up on the screen = nothing happens and it returns at once.
 */
public final class PopupGuard {

    private static final By POPUP_TEXT = By.xpath("//*[contains(normalize-space(text()),'is almost here')]");

    /** A close button: aria-label / title with "close", a x / X / the multiplication sign, or an icon-only button. */
    private static final String CLOSE_LIKE =
            "(contains(translate(@aria-label,'CLOSE','close'),'close') or contains(translate(@title,'CLOSE','close'),'close')"
                    + " or normalize-space()='\u00d7' or normalize-space()='\u2715' or normalize-space()='x' or normalize-space()='X'"
                    + " or normalize-space()='')";

    /** The close button inside the box that holds the "is almost here" text. */
    private static final By POPUP_CLOSE = By.xpath(
            "(//*[contains(normalize-space(text()),'is almost here')]/ancestor::div[.//button[" + CLOSE_LIKE + "]])[last()]"
                    + "//button[" + CLOSE_LIKE + "]");

    private PopupGuard() {
    }

    /** Closes the pop-up if it is on the screen right now. Returns true if it was there. */
    public static boolean dismissIfShown(WebDriver driver) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);      // "is it there?" must not wait 20 s
        try {
            return closeIt(driver);
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
        }
    }

    /** The pop-up shows a moment after a page loads: give it up to N seconds to appear, then close it. */
    public static boolean waitAndDismiss(WebDriver driver, int seconds) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            if (dismissIfShown(driver)) {
                return true;
            }
            pause(300);
        } while (System.currentTimeMillis() < end);
        return false;
    }

    private static boolean closeIt(WebDriver driver) {
        try {
            List<WebElement> shown = driver.findElements(POPUP_TEXT);
            if (shown.isEmpty() || !shown.get(0).isDisplayed()) {
                return false;
            }

            List<WebElement> close = driver.findElements(POPUP_CLOSE);
            if (!close.isEmpty() && close.get(0).isDisplayed()) {
                WebElement x = close.get(0);
                UiPacer.act(driver, x, "Close the festive pop-up");
                try {
                    x.click();
                } catch (ElementClickInterceptedException e) {
                    ((JavascriptExecutor) driver).executeScript("arguments[0].click();", x);
                }
            } else {
                driver.findElement(By.tagName("body")).sendKeys(Keys.ESCAPE);   // no close button found
            }
            waitUntilGone(driver);
            return true;
        } catch (StaleElementReferenceException | NoSuchElementException e) {
            return false;       // it closed by itself while we were looking
        }
    }

    private static void waitUntilGone(WebDriver driver) {
        long end = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < end) {
            List<WebElement> shown = driver.findElements(POPUP_TEXT);
            if (shown.isEmpty() || !shown.get(0).isDisplayed()) {
                return;
            }
            pause(200);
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