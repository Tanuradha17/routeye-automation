package com.routeye.framework.pages.client;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;

import com.routeye.framework.pages.BasePage;

public class SettingListPage extends BasePage {

    /** Export menu options, with the file extension(s) each one should download as. */
    public enum ExportFormat {
        PDF(".pdf"),
        EXCEL(".xlsx", ".xls"),
        CSV(".csv");

        private final String[] extensions;

        ExportFormat(String... extensions) {
            this.extensions = extensions;
        }

        public String[] extensions() {
            return extensions;
        }
    }

    private final By devicesTab = By.cssSelector("div[role='tab'][data-tab-label='Devices']");
    private final By addButton = By.xpath("//button[normalize-space()='+ Add']");
    private final By exportButton = By.xpath("//span[normalize-space()='Export']");
    private final By searchInput = By.cssSelector("input[placeholder='Search for device']");

    public SettingListPage(WebDriver driver) {
        super(driver);
    }

    public SettingListPage goToDevicesTab() {
        click(devicesTab);
        return this;
    }

    /** @return a fresh AddDevicePage, since clicking this opens the Add Device form */
    public AddSettingPage clickAdd() {
        click(addButton);
        return new AddSettingPage(driver);
    }

    /**
     * Waits until the list toolbar is showing. After saving a device this
     * doubles as the check that the app returned to the list.
     */
    public SettingListPage waitUntilLoaded() {
        waitUtils.waitForVisible(exportButton);
        return this;
    }

    /** Opens the Export menu and clicks the given format. */
    public void exportAs(ExportFormat format) {
        click(exportButton);
        By option = By.xpath("//button[.//span[normalize-space()='" + format.name() + "']]");
        click(option);
    }

    public void search(String term) {
        type(searchInput, term);
    }

    /** True if a visible cell on the list shows exactly this text (model name, manufacturer, IP...). */
    public boolean isCellShown(String text) {
        return isDisplayed(deviceCell(text));
    }

    /** True if no visible cell shows this device model name (waits for it to disappear). */
    public boolean isDeviceNotListed(String deviceModelName) {
        try {
            return waitUtils.waitForInvisible(deviceCell(deviceModelName));
        } catch (TimeoutException e) {
            return false;
        }
    }

    private By deviceCell(String deviceModelName) {
        return By.xpath("//*[normalize-space(text())='" + deviceModelName + "']");
    }
}

