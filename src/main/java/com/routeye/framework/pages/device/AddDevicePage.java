package com.routeye.framework.pages.device;

import com.routeye.framework.models.DeviceRequest;
import com.routeye.framework.pages.BasePage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/**
 * Settings -> Devices -> + Add: the Add Device form.
 *
 * Input ids on this app are random per page load, so locators are
 * placeholder-based. Device Type is a custom combobox with three options
 * (IoT Device / Smart Lock / GPS Tracker); it is handled with
 * selectFromDropdown(), which assumes there is no search box. If it times
 * out on the option click, the dropdown has a search box - switch to
 * selectFromSearchableDropdown().
 *
 * Status is pre-filled "Active" and left untouched.
 */
public class AddDevicePage extends BasePage {

    private final By deviceModelNameInput =
            By.cssSelector("input[placeholder='Enter device model name']");
    private final By manufacturerNameInput =
            By.cssSelector("input[placeholder='Enter device manufacturer name']");
    private final By deviceTypeCombobox =
            By.xpath("//span[normalize-space()='Select Device Type']/ancestor::div[@role='combobox']");
    private final By ipAddressInput = By.cssSelector("input[placeholder='192.168.1.100']");
    private final By portInput = By.cssSelector("input[placeholder='8080']");

    private final By saveButton = By.xpath("//button[normalize-space()='Save']");

    public AddDevicePage(WebDriver driver) {
        super(driver);
    }

    public void fillAndSubmit(DeviceRequest request) {
        type(deviceModelNameInput, request.getDeviceModelName());
        type(manufacturerNameInput, request.getManufacturerName());
        selectFromDropdown(deviceTypeCombobox, request.getDeviceType());
        type(ipAddressInput, request.getIpAddress());
        type(portInput, request.getPort());

        clickSave();
    }

    public void clickSave() {
        click(saveButton);
    }
}