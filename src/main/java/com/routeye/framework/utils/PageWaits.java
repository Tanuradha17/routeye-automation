package com.routeye.framework.utils;

import com.routeye.framework.config.ConfigReader;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.function.BooleanSupplier;

/**
 * "Wait until this becomes true" helpers for conditions WaitUtils doesn't
 * cover (a list total changing, a URL changing, a card appearing...).
 * Uses the same explicit.wait timeout as the rest of the framework and never
 * throws on timeout - it just returns false so a test can report it.
 */
public final class PageWaits {

    private PageWaits() {
    }

    /**
     * Polls the condition until it is true or explicit.wait seconds pass.
     * The implicit wait is switched off while polling (otherwise every look for
     * an element that isn't there would stall for the implicit wait on top of
     * this wait) and put back afterwards.
     */
    public static boolean until(WebDriver driver, BooleanSupplier condition) {
        Duration implicitWait = driver.manage().timeouts().getImplicitWaitTimeout();
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(ConfigReader.getInt("explicit.wait")));
            return wait.until(d -> {
                try {
                    return condition.getAsBoolean();
                } catch (StaleElementReferenceException e) {
                    return false; // page re-rendered while we looked - check again
                }
            });
        } catch (TimeoutException e) {
            return false;
        } finally {
            driver.manage().timeouts().implicitlyWait(implicitWait);
        }
    }

    /** Waits until the current URL contains the text (ignoring case). */
    public static boolean urlContains(WebDriver driver, String fragment) {
        return until(driver, () -> driver.getCurrentUrl().toLowerCase().contains(fragment.toLowerCase()));
    }
}