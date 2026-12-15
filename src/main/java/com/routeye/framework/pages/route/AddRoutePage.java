package com.routeye.framework.pages.route;

import com.routeye.framework.models.RouteRequest;
import com.routeye.framework.pages.BasePage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/**
 * "Create Route" side panel on routeye.com/geo-location/routes.
 *
 * Required: Origin, Destination, Travel Mode, Route Name.
 * Optional: Loop Route, stoppages, Reference ID.
 * Flow: pick locations -> Calculate Route -> name it -> Create Route.
 *
 * TODO (needs one DevTools check): Origin/Destination are assumed to use the same
 * role="combobox" + "Search options..." pattern as the geofence pickers in
 * TripCreationPage. Travel Mode looks like a native <select>.
 */
public class AddRoutePage extends BasePage {

    private final By loopRouteCheckbox = By.xpath("//label[contains(normalize-space(),'Loop Route')]//input");
    private final By originCombobox =
            By.xpath("//label[starts-with(normalize-space(),'Origin')]/following::div[@role='combobox'][1]");
    private final By destinationCombobox =
            By.xpath("//label[starts-with(normalize-space(),'Destination')]/following::div[@role='combobox'][1]");
    private final By addStoppageButton = By.xpath("//button[contains(normalize-space(),'Add Stoppage')]");
    private final By travelModeSelect =
            By.xpath("//label[starts-with(normalize-space(),'Travel Mode')]/following::select[1]");
    private final By calculateRouteButton = By.xpath("//button[normalize-space()='Calculate Route']");
    private final By routeNameInput = By.cssSelector("input[placeholder='Enter route name']");
    private final By referenceIdInput = By.cssSelector("input[placeholder='Enter reference ID (optional)']");
    private final By createRouteButton = By.xpath("//button[normalize-space()='Create Route']");

    public AddRoutePage(WebDriver driver) {
        super(driver);
    }

    public void fillAndSubmit(RouteRequest r) {
        if (r.isLoopRoute()) {
            click(loopRouteCheckbox);
        }

        selectFromSearchableDropdown(originCombobox, r.getOriginSearchTerm(), r.getOriginMatchText());

        for (String[] stop : r.getStoppages()) {
            click(addStoppageButton);
            By newStop = By.xpath("(//div[@role='combobox'])[last()-1]");   // TODO verify index
            selectFromSearchableDropdown(newStop, stop[0], stop[1]);
        }

        selectFromSearchableDropdown(destinationCombobox, r.getDestinationSearchTerm(), r.getDestinationMatchText());

        WebElement mode = waitUtils.waitForVisible(travelModeSelect);
        new Select(mode).selectByVisibleText(r.getTravelMode());

        click(calculateRouteButton);

        type(routeNameInput, r.getRouteName());
        if (r.getReferenceId() != null && !r.getReferenceId().isBlank()) {
            type(referenceIdInput, r.getReferenceId());
        }
        click(createRouteButton);
    }
}
