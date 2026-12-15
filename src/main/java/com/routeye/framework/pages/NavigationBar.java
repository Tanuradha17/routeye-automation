package com.routeye.framework.pages;

import org.openqa.selenium.By;
import com.routeye.framework.pages.geolocation.GeoLocationListPage;

import org.openqa.selenium.WebDriver;

public class NavigationBar extends BasePage {

    private final By tripsLink = By.xpath("//a[@data-tooltip-content='TRIPS']");

    public NavigationBar(WebDriver driver) {
        super(driver);
    }

    public void goToTrips() {
        click(tripsLink);
    }


private final By settingsLink = By.cssSelector("a[href='/settings']");

private final By accountLink = By.cssSelector("a[href='/account']");

//Sidebar item "GEO-LOCATION & ROUTES" -> routeye.com/geo-location
private final By geoLocationLink = By.cssSelector("a[href^='/geo-location']");

public void goToSettings() {
    click(settingsLink);
}

public void goToAccount() {
    click(accountLink);
}


public GeoLocationListPage goToGeoLocation() {
    click(geoLocationLink);
    return new GeoLocationListPage(driver);
}

}