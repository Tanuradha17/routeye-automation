package com.routeye.framework.pages.client;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.TripRatesRequest;
import com.routeye.framework.pages.BasePage;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.util.List;

public class AddTripRatesPage extends BasePage {

    private final By tripRateNameInput = By.cssSelector("input[placeholder='Enter trip rate name']");
    private final By rateUnitPriceInput = By.cssSelector("input[placeholder='Enter unit price']");
    private final By saveButton = By.xpath("//button[normalize-space()='Save']");

    public AddTripRatesPage(WebDriver driver) {
        super(driver);
    }

    public void fillAndSubmit(TripRatesRequest request) {
        type(tripRateNameInput, request.getTripRateName());
        replaceDropdown("Rate Logic", request.getRateLogic());
        type(rateUnitPriceInput, request.getRateUnitPrice());
        replaceDropdown("Currency", request.getCurrencyType());
        replaceDropdown("Tax Included", request.getTaxIncluded());

        // Tax Billing Type only shows up when Tax Included = Yes
        if ("yes".equalsIgnoreCase(request.getTaxIncluded())) {
            replaceDropdown("Tax Billing Type", request.getTaxBillingType());
        }

        clickSave();
    }

    public void clickSave() {
        click(saveButton);
    }

    /**
     * Rate Logic, Currency and Tax Included come pre-filled (Per trip / INR / No) with an X button.
     * Clicks the X to remove the old value, then picks the one from config.properties.
     * A dropdown with no value yet (no X button) is simply picked.
     */
    private void replaceDropdown(String label, String option) {
        if (option == null || option.isBlank()) {
            return;                                   // nothing in config - keep the form's default
        }
        By dropdown = By.xpath("(//*[starts-with(normalize-space(text())," + literal(label) + ")])[1]"
                + "/following::div[@role='combobox'][1]");
        WebElement box = waitUtils.waitForVisible(dropdown);

        boolean cleared = false;
        for (WebElement clear : findQuickly(box, By.xpath(".//button[@type='button']"))) {   // the X button
            if (clear.isDisplayed()) {
                safeClick(clear);
                cleared = true;
                break;
            }
        }

        // if clearing already opened the list, don't click the dropdown again (that would close it)
        box = waitUtils.waitForVisible(dropdown);
        if (cleared && "true".equals(box.getAttribute("aria-expanded"))) {
            click(By.xpath("//span[contains(@class,'flex-1 truncate') and normalize-space()=" + literal(option) + "]"));
        } else {
            selectFromDropdown(dropdown, option);
        }
    }

    /** Finds children without waiting out the 20s implicit wait when there are none. */
    private List<WebElement> findQuickly(WebElement parent, By by) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            return parent.findElements(by);
        } finally {
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
        }
    }

    private void safeClick(WebElement element) {
        try {
            element.click();
        } catch (ElementClickInterceptedException e) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
        }
    }

    /** XPath string literal that is safe for text containing quotes. */
    private static String literal(String text) {
        if (!text.contains("'")) {
            return "'" + text + "'";
        }
        if (!text.contains("\"")) {
            return "\"" + text + "\"";
        }
        return "concat('" + text.replace("'", "', \"'\", '") + "')";
    }
}
