package com.routeye.framework.pages.route;

import com.routeye.framework.pages.BasePage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/** routeye.com/geo-location/routes - map with "Create Route" and "View Route List". */
public class RouteListPage extends BasePage {

    private final By createRouteButton = By.xpath("//button[normalize-space()='Create Route']");
    private final By viewRouteListButton = By.xpath("//button[normalize-space()='View Route List']");

    public RouteListPage(WebDriver driver) {
        super(driver);
    }

    public AddRoutePage clickCreateRoute() {
        click(createRouteButton);
        return new AddRoutePage(driver);
    }

    public RouteListPage openRouteList() {
        click(viewRouteListButton);
        return this;
    }

    public boolean isRoutePresent(String routeName) {
        By row = By.xpath("//*[normalize-space(text())='" + routeName + "']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.presenceOfElementLocated(row));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

