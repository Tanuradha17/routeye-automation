package com.routeye.framework.pages.client;

import com.routeye.framework.models.ClientRequest;
import com.routeye.framework.models.VehicleRequest;
import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.WaitUtils;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

/**
 * routeye.com/settings/clients/add - the Add Client form.
 *
 * All text-input ids on this form (e.g. id="input-2y475ckcw") are randomly
 * generated per page load - confirmed by inspecting the same field twice
 * and seeing the id change - so every locator here is placeholder-based
 * instead.
 *
 * State Name and Status are custom comboboxes (role="combobox") with no
 * search box, unlike the geofence/device pickers in TripCreationPage -
 * handled via BasePage.selectFromDropdown() rather than
 * selectFromSearchableDropdown().
 *
 * Required fields: Client Name, Contact Name, Contact No, State Name,
 * City Name, Status. Optional (skipped if blank on the request): Email,
 * Pan Number, Aadhar Number, GST Number, Remark.
 */
public class AddVehiclePage extends BasePage {

    private final By vehicleBrandNameInput  = By.cssSelector("input[placeholder*='Enter vehicle brand name']");
    private final By vehicleModelNameInput  = By.cssSelector("input[placeholder*='Enter vehicle model name']");
    private final By compactionTypeCombobox = By.xpath("//span[normalize-space()='Select Compaction Type']/ancestor::div[@role='combobox']");
    
    private final By assetTypeCombobox = By.xpath("//span[normalize-space()='Select Asset Type']/ancestor::div[@role='combobox']");
    
    private final By vehicleTypeCombobox = By.xpath(
            "(//*[starts-with(normalize-space(text()),'Vehicle Type')])[1]/following::div[@role='combobox'][1]");
    
 

    private final By saveButton = By.xpath("//button[normalize-space()='Save']");
    
    

    public AddVehiclePage(WebDriver driver) {
        super(driver);
    }

    /**
     * Fills every field on the Add Client form from the given request and
     * clicks Save. Optional fields are only typed if present on the request.
     */
    
    
    public void fillAndSubmit(VehicleRequest request) {

        type(vehicleBrandNameInput, request.getvehicleBrandName());
        type(vehicleModelNameInput, request.getVehicleModelName());

        selectFromDropdown(compactionTypeCombobox, request.getCompactionType());
        selectFromDropdown(assetTypeCombobox, request.getAssetType());

        // Wait for Vehicle Type dropdown
        waitUtils.waitForClickable(vehicleTypeCombobox);

        selectFromDropdown(vehicleTypeCombobox, request.getVehicleType());

        clickSave();
    }
    

    private void typeIfPresent(By locator, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        type(locator, value);
    }

    /**
     * Save is disabled (via the `disabled` attribute) until all required
     * fields pass validation - click(By) already waits for clickability,
     * so this naturally waits for that too.
     */
    public void clickSave() {
        click(saveButton);
    }
}
