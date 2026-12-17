package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.core.DriverFactory;
import com.routeye.framework.pages.LoginPage;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeSuite;


public class BaseTest {

    protected static WebDriver driver;
    private static boolean loggedIn = false;

    @BeforeSuite(alwaysRun = true)
    public void suiteSetUp() {
        DriverFactory.initDriver();
        driver = DriverFactory.getDriver();
        loggedIn = false;
    }

    @BeforeMethod(alwaysRun = true)
    public void ensureDriverReady() {
        if (driver == null) {
            DriverFactory.initDriver();
            driver = DriverFactory.getDriver();
            loggedIn = false;
        }
    }

    protected void ensureLoggedIn() {
        if (!loggedIn) {
            new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                    ConfigReader.get("test.username"), ConfigReader.get("test.password"));
            loggedIn = true;
        }
    }

    @AfterSuite(alwaysRun = true)
    public void suiteTearDown() {
        DriverFactory.quitDriver();
        driver = null;
        loggedIn = false;
    }
}