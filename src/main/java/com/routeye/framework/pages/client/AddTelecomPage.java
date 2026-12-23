
package com.routeye.framework.pages.client;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import com.routeye.framework.models.TelecomRequest;
import com.routeye.framework.pages.BasePage;


public class AddTelecomPage extends BasePage {

    private final By telecomServiceProviderNameInput =
            By.cssSelector("input[placeholder='Enter Telecom Service Provider Name']");
    
    private final By telecomOperatorNameInput =
            By.cssSelector("input[placeholder='Enter telecom operator name']");
    

    
    private final By saveButton = By.xpath("//button[normalize-space()='Save']");

    public AddTelecomPage(WebDriver driver) {
        super(driver);
    }

    public void fillAndSubmitService(TelecomRequest request) {
        type(telecomServiceProviderNameInput, request.getTelecomServiceProviderName());
        

        clickSave();
    }
    
    public void fillAndSubmitOperator(TelecomRequest request2) {
        type(telecomOperatorNameInput, request2.getTelecomOperatorName());
        

        clickSave();
    }
    

    public void clickSave() {
        click(saveButton);
    }
}
