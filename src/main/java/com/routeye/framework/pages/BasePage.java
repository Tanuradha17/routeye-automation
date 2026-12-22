package com.routeye.framework.pages;

import com.routeye.framework.pages.common.BaseListPage;
import com.routeye.framework.utils.WaitUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.ElementClickInterceptedException;    // NEW
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;                     // NEW
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;        // NEW
import org.openqa.selenium.support.ui.WebDriverWait;             // NEW

import java.time.Duration;                                       // NEW
import java.util.function.Supplier;
import com.routeye.framework.utils.UiPacer;

/**
 * Every Page Object extends this. Keeps common, reusable Selenium actions
 * in one place instead of duplicating driver.findElement(...) everywhere.
 */
public abstract class BasePage {
    protected final WebDriver driver;
    protected final WaitUtils waitUtils;
    protected BasePage(WebDriver driver) {
        this.driver = driver;
        this.waitUtils = new WaitUtils(driver);
        // Enables @FindBy annotations in subclasses
        PageFactory.initElements(driver, this);
    }
    protected void click(By locator) {
        int attempts = 3;
        for (int i = 1; i <= attempts; i++) {
            try {
                waitUtils.waitForClickable(locator).click();
                return;
            } catch (StaleElementReferenceException e) {
                if (i == attempts) {
                    throw e;
                }
                // Element was replaced by a re-render between locating and
                // clicking - re-locate fresh and retry, up to `attempts` times.
            }
        }
    }
    protected void click(WebElement element) {
        element.click();
    }
    
    /** Clicks a Settings tab. If a toast is covering it, waits for it to fade, then falls back to a JS click. */
    protected void clickTab(By tab) {
        WebElement el = waitUtils.waitForClickable(tab);
        try {
            el.click();
        } catch (ElementClickInterceptedException e) {
            BaseListPage.pause(2000);                                    // let the toast disappear
            try {
                waitUtils.waitForClickable(tab).click();
            } catch (ElementClickInterceptedException again) {
                ((JavascriptExecutor) driver).executeScript(
                        "arguments[0].click();", driver.findElement(tab));
            }
        }
    }
    
	protected void type(By locator, String text) {
        WebElement el = waitUtils.waitForVisible(locator);
        el.clear();
        el.sendKeys(text);
    }
    protected String getText(By locator) {
        return waitUtils.waitForVisible(locator).getText();
    }
    /**
     * Types into a field without clearing it first (useful when the field is
     * meant to accept comma-separated additions, e.g. "Enter Mobile Numbers with comma(,)").
     */
    protected void typeWithoutClear(By locator, String text) {
        waitUtils.waitForVisible(locator).sendKeys(text);
    }
    /**
     * Handles the "searchable combobox" pattern used all over Routeye
     * (device pickers, geofence pickers, route pickers, etc.):
     *   1. click the combobox to open it (retries if the dropdown doesn't open)
     *   2. type a search term into the options filter
     *   3. click the option whose text contains the given match text
     *
     * @param comboboxTrigger element that opens the dropdown when clicked
     * @param searchTerm      text typed into the "Search options..." box
     * @param optionMatchText visible text (or partial text) of the option to select
     */
    protected void selectFromSearchableDropdown(By comboboxTrigger, String searchTerm, String optionMatchText)
    {
        By searchBox = By.xpath("//input[@placeholder='Search options...']");
        boolean opened = false;

        for (int attempt = 1; attempt <= 3 && !opened; attempt++) {
            try {
                WebElement trigger = waitUtils.waitForClickable(comboboxTrigger);
                if (attempt == 1) {
                    trigger.click();
                } else {
                    // normal click didn't open it - fall back to a JavaScript click
                    ((JavascriptExecutor) driver).executeScript("arguments[0].click();", trigger);
                }
                new WebDriverWait(driver, Duration.ofSeconds(5))
                        .until(ExpectedConditions.visibilityOfElementLocated(searchBox));
                opened = true;
            } catch (TimeoutException | ElementClickInterceptedException | StaleElementReferenceException e) {
                // dropdown did not open (or element re-rendered) - try again
            }
        }
        if (!opened) {
            throw new RuntimeException("Dropdown did not open after 3 attempts: " + comboboxTrigger);
        }

        waitUtils.waitForVisible(searchBox).sendKeys(searchTerm);
        By matchingOption = By.xpath(
                "//span[contains(normalize-space(),'" + optionMatchText + "')]");
        click(matchingOption);
    }
    protected boolean isDisplayed(By locator) {
        try {
            return waitUtils.waitForVisible(locator).isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }
    // ------------------------------------------------------------------ instant checks + paced click
    //
    // The driver has a 20 second IMPLICIT wait (implicit.wait). With it, every findElement /
    // findElements that finds nothing stalls for the full 20 seconds before answering "no".
    // For questions like "is the panel closed?" that is exactly the wrong behaviour, so these
    // helpers switch the implicit wait off for the duration of the look and put it back.

    /** Runs a lookup with the implicit wait switched off, then restores it. */
    protected <T> T withoutImplicitWait(Supplier<T> lookup) {
        Duration implicit = driver.manage().timeouts().getImplicitWaitTimeout();
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            return lookup.get();
        } finally {
            driver.manage().timeouts().implicitlyWait(implicit);
        }
    }

    /** True if the element is in the page right now (answers instantly, never waits). */
    protected boolean existsNow(By locator) {
        return withoutImplicitWait(() -> !driver.findElements(locator).isEmpty());
    }

    /** True if at least one matching element is displayed right now (answers instantly, never waits). */
    protected boolean isShownNow(By locator) {
        return withoutImplicitWait(() -> {
            for (WebElement element : driver.findElements(locator)) {
                try {
                    if (element.isDisplayed()) {
                        return true;
                    }
                } catch (StaleElementReferenceException e) {
                    // re-rendered while we looked - ignore this one
                }
            }
            return false;
        });
    }

    /**
     * Clicks like a person would: waits for the element, scrolls it into view (the Asset Details
     * panel is longer than the screen), shows what is about to be clicked, pauses one beat, clicks.
     * Retries if the page re-renders; the last attempt clicks through JavaScript.
     */
    protected void clickStep(By locator, String what) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                WebElement element = waitUtils.waitForVisible(locator);
                js.executeScript("arguments[0].scrollIntoView({block:'center', inline:'nearest'});", element);
                element = waitUtils.waitForClickable(locator);
                UiPacer.act(driver, element, what);
                if (attempt == 3) {
                    js.executeScript("arguments[0].click();", element);
                } else {
                    element.click();
                }
                return;
            } catch (StaleElementReferenceException | ElementClickInterceptedException e) {
                if (attempt == 3) {
                    throw e;
                }
            }
        }
    }

    public String getTitle() {
        return driver.getTitle();
    }
    public String getCurrentUrl() {
        return driver.getCurrentUrl();
    }
    public void open(String url) {
        driver.get(url);
    }
    /**
     * Handles the plain "click combobox -> click option" pattern, used by
     * comboboxes that have no search box (e.g. State Name, Status on the
     * Add Client form) - as opposed to selectFromSearchableDropdown above,
     * which types a search term first.
     *
     * @param comboboxTrigger element that opens the dropdown when clicked
     * @param optionMatchText visible text (or partial text) of the option to select
     */
    protected void selectFromDropdown(By comboboxTrigger, String optionMatchText) {
        click(comboboxTrigger);
        By matchingOption = By.xpath(
                "//span[contains(@class,'flex-1 truncate') and normalize-space()='" + optionMatchText + "']");
        click(matchingOption);
    }
    protected void setDateTimeValue(By locator, String value) {
        WebElement el = waitUtils.waitForVisible(locator);
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript(
                "var nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;"
                        + "nativeSetter.call(arguments[0], arguments[1]);"
                        + "arguments[0].dispatchEvent(new Event('input', { bubbles: true }));"
                        + "arguments[0].dispatchEvent(new Event('change', { bubbles: true }));",
                el, value);
    }
}