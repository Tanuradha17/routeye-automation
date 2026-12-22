package com.routeye.framework.pages.client;

import com.routeye.framework.pages.common.BaseListPage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/**
 * Settings -> Clients list page. Table reading, search, sort, filter, export and
 * pagination all come from BaseListPage; only what is specific to Clients lives here.
 */
public class TripRatesListPage extends BaseListPage {

    private final By tripRatesTab = By.cssSelector("div[role='tab'][data-tab-label='Trip Rates']");
	//private final By tripRatesTab = By.xpath("//span[normalize-space()='Trip Rates']");
	
    private final By addButton = By.xpath("//button[normalize-space()='+ Add']");

    public TripRatesListPage(WebDriver driver) {
        super(driver);
    }

    public TripRatesListPage goTotripRatesTab() {
    	clickTab(tripRatesTab);
        return this;
    }

    public AddTripRatesPage clickAdd() {
        click(addButton);
        return new AddTripRatesPage(driver);
    }

    /** Kept so existing tests keep compiling - same as search(text). */
    public TripRatesListPage searchClient(String text) {
        search(text);
        return this;
    }

    /** Returns true if a client with this exact name appears in the list. */
    public boolean isTripRatePresent(String tripRateName) {
        By tripRateRow = By.xpath("//*[normalize-space(text())='" +tripRateName + "']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.visibilityOfElementLocated(tripRateRow));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

