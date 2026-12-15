package com.routeye.framework.pages.account;

import com.routeye.framework.pages.BasePage;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

public class AccountListPage extends BasePage {

    private final By addButton = By.xpath("//button[normalize-space()='+ Add']");

    public AccountListPage(WebDriver driver) {
        super(driver);
    }

    public AddAccountPage clickAdd() {
        click(addButton);
        return new AddAccountPage(driver);
    }
    
    public boolean isClientPresent(String clientName) {
        By clientRow = By.xpath("//*[normalize-space(text())='" + clientName + "']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.visibilityOfElementLocated(clientRow));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}