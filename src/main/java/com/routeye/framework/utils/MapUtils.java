package com.routeye.framework.utils;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;

/**
 * The Google map is canvas-based, so shapes can't be located - they are drawn
 * with mouse offsets from the map's centre. Prefer typing Latitude/Longitude/
 * Radius where the form offers those fields; use this only to start a shape.
 */
public class MapUtils {

    // TODO: confirm in DevTools - Google Maps normally renders inside div.gm-style
    private static final By MAP = By.cssSelector("div.gm-style");

    private MapUtils() { }

    public static void clickMapCentre(WebDriver driver) {
        WebElement map = driver.findElement(MAP);
        new Actions(driver).moveToElement(map).click().perform();
    }

    public static void drawRectangle(WebDriver driver) {
        WebElement map = driver.findElement(MAP);
        new Actions(driver)
                .moveToElement(map, -60, -40).click()
                .moveByOffset(120, 80).click()
                .perform();
    }

    public static void drawPolygon(WebDriver driver) {
        WebElement map = driver.findElement(MAP);
        new Actions(driver)
                .moveToElement(map, -60, -40).click()
                .moveByOffset(120, 0).click()
                .moveByOffset(0, 90).click()
                .moveByOffset(-120, 0).click()
                .moveByOffset(60, -45).doubleClick()   // double-click closes the polygon (verify)
                .perform();
    }
}
