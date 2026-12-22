package com.routeye.framework.pages.client;

import org.openqa.selenium.By;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;

import com.routeye.framework.pages.common.BaseListPage;

/**
 * Settings -> Devices list page. Table reading, search, sort, filter, export (by text)
 * and pagination come from BaseListPage.
 */
public class DeviceListPage extends BaseListPage {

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
    private final By toolbarExport = By.xpath("//span[normalize-space()='Export']");

    public DeviceListPage(WebDriver driver) {
        super(driver);
    }

    public DeviceListPage goToDevicesTab() {
        click(devicesTab);
        return this;
    }

    /** @return a fresh AddDevicePage, since clicking this opens the Add Device form */
    public AddDevicePage clickAdd() {
        click(addButton);
        return new AddDevicePage(driver);
    }

    /**
     * Waits until the list toolbar is showing. After saving a device this
     * doubles as the check that the app returned to the list.
     */
    public DeviceListPage waitUntilLoaded() {
        waitUtils.waitForVisible(toolbarExport);
        return this;
    }

    /** Same as exportAs(String) - lets older code pass the enum. */
    public void exportAs(ExportFormat format) {
        exportAs(format.name());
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
    
    /** Kept so existing tests keep compiling - same as search(text). */
    public DeviceListPage searchDevice(String text) {
        search(text);
        return this;
    }

    private By deviceCell(String deviceModelName) {
        return By.xpath("//*[normalize-space(text())='" + deviceModelName + "']");
    }
}
