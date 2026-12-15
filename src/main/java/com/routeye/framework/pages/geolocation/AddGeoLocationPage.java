package com.routeye.framework.pages.geolocation;

import com.routeye.framework.models.GeoLocationRequest;
import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.MapUtils;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/**
 * "Create Geo-Location" side panel on routeye.com/geo-location.
 *
 * Required: shape, Geo-Location Name, State, Latitude, Longitude, Radius (circle).
 * Optional: Phone Number, Color, Reference ID, Tags.
 * Address is read-only and auto-filled once the shape is placed.
 *
 * TODO (needs one DevTools check): State and Tags both show the placeholder
 * "Select...", so they are located by their label text. If the labels are not
 * <label> elements, adjust stateCombobox / tagsCombobox below.
 */
public class AddGeoLocationPage extends BasePage {

    private final By nameInput      = By.cssSelector("input[placeholder='Enter Geo-Location Name']");
    private final By phoneInput     = By.cssSelector("input[placeholder='Enter Phone Number']");
    private final By addressInput   = By.cssSelector("input[placeholder='Address will be auto-filled']");
    private final By referenceInput = By.cssSelector("input[placeholder='Enter reference ID (optional)']");

    private final By tagsCombobox =
            By.xpath("//label[starts-with(normalize-space(),'Tags')]/following::div[@role='combobox'][1]");
    private final By stateCombobox =
            By.xpath("//label[starts-with(normalize-space(),'State')]/following::div[@role='combobox'][1]");

    private final By latitudeInput  =
            By.xpath("//label[starts-with(normalize-space(),'Latitude')]/following::input[1]");
    private final By longitudeInput =
            By.xpath("//label[starts-with(normalize-space(),'Longitude')]/following::input[1]");
    private final By radiusInput    =
            By.xpath("//label[starts-with(normalize-space(),'Radius')]/following::input[1]");

    private final By saveButton  = By.xpath("//button[normalize-space()='Save']");
    private final By closeButton = By.xpath("//button[normalize-space()='Close']");

    public AddGeoLocationPage(WebDriver driver) {
        super(driver);
    }

    public AddGeoLocationPage selectShape(String shape) {
        click(By.xpath("//button[.//*[normalize-space()='" + shape + "']]"));
        return this;
    }

    /** Colour swatches are plain circles under the "Color" label (index 0-5). */
    public AddGeoLocationPage selectColor(int index) {
        click(By.xpath("(//label[starts-with(normalize-space(),'Color')]/following::button[position()<=6])["
                + (index + 1) + "]"));
        return this;
    }

    public void fillAndSubmit(GeoLocationRequest r) {
        selectShape(r.getShape());
        placeShapeOnMap(r.getShape());

        // Circle: the form exposes lat/long/radius as inputs, which is far more
        // stable than relying on where the canvas click landed.
        if ("Circle".equalsIgnoreCase(r.getShape())) {
            type(latitudeInput, r.getLatitude());
            type(longitudeInput, r.getLongitude());
            type(radiusInput, r.getRadiusMeters());
        }

        type(nameInput, r.getName());
        if (notBlank(r.getPhone())) type(phoneInput, r.getPhone());
        selectColor(r.getColorIndex());
        if (notBlank(r.getReferenceId())) type(referenceInput, r.getReferenceId());
        if (notBlank(r.getTag())) selectFromSearchableDropdown(tagsCombobox, r.getTag(), r.getTag());
        selectFromSearchableDropdown(stateCombobox, r.getState(), r.getState());

        waitForAddressAutoFill();
        clickSave();
    }

    private void placeShapeOnMap(String shape) {
        switch (shape.toLowerCase()) {
            case "rectangle": MapUtils.drawRectangle(driver); break;
            case "polygon":   MapUtils.drawPolygon(driver);   break;
            default:          MapUtils.clickMapCentre(driver);
        }
    }

    /** Address is read-only and filled by reverse-geocoding, so wait for it before Save. */
    private void waitForAddressAutoFill() {
        new WebDriverWait(driver, Duration.ofSeconds(15)).until(d -> {
            String v = d.findElement(addressInput).getAttribute("value");
            return v != null && !v.isBlank();
        });
    }

    public void clickSave()  { click(saveButton); }
    public void clickClose() { click(closeButton); }

    private boolean notBlank(String s) { return s != null && !s.isBlank(); }
}
