package com.routeye.framework.pages.geolocation;

import com.routeye.framework.pages.BasePage;
import com.routeye.framework.pages.route.RouteListPage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/** routeye.com/geo-location - map + right-hand list of saved geo-locations. */
public class GeoLocationListPage extends BasePage {

    private final By createGeoLocationButton = By.xpath("//button[normalize-space()='Create Geo-Location']");
    private final By searchInput = By.cssSelector("input[placeholder='Search locations...']");
    private final By routesTab = By.xpath("//button[normalize-space()='Routes']");

    public GeoLocationListPage(WebDriver driver) {
        super(driver);
    }

    public AddGeoLocationPage clickCreateGeoLocation() {
        click(createGeoLocationButton);
        return new AddGeoLocationPage(driver);
    }

    public RouteListPage goToRoutesTab() {
        click(routesTab);
        return new RouteListPage(driver);
    }

    /** Searches the list for the name and returns true if a card with that exact name shows up. */
    public boolean isGeoLocationPresent(String name) {
        type(searchInput, name);
        // Card titles are visually truncated ("Alembic Pharmaceutica...") but the full
        // text is still in the DOM, so match on text content.
        By card = By.xpath("//*[normalize-space(text())='" + name + "']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.presenceOfElementLocated(card));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
