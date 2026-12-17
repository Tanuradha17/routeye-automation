package com.routeye.framework.pages.client;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

import com.routeye.framework.models.SettingRequest;
import com.routeye.framework.pages.BasePage;


public class AddSettingPage extends BasePage {

    private final By deviceModelNameInput =
            By.cssSelector("input[placeholder='Enter device model name']");
    private final By manufacturerNameInput =
            By.cssSelector("input[placeholder='Enter device manufacturer name']");
    private final By deviceTypeCombobox =
            By.xpath("//span[normalize-space()='Select Device Type']/ancestor::div[@role='combobox']");
    private final By ipAddressInput = By.cssSelector("input[placeholder='192.168.1.100']");
    private final By portInput = By.cssSelector("input[placeholder='8080']");

    private final By saveButton = By.xpath("//button[normalize-space()='Save']");

    public AddSettingPage(WebDriver driver) {
        super(driver);
    }

    public void fillAndSubmit(SettingRequest request) {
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
