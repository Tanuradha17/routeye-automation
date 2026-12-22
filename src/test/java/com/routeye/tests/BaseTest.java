package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.core.DriverFactory;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeSuite;
import org.testng.annotations.Test;

import java.lang.reflect.Method;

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

    /**
     * Puts the test case's id and name (the @Test description, e.g. "TC_MON_204 | Speed filter ...")
     * on the banner at the top of the page, so whoever is watching knows which case is running.
     * Runs after ensureDriverReady (a superclass method runs first); subclasses add their own set-up after it.
     */
    @BeforeMethod(alwaysRun = true)
    public void announceTestCase(Method method) {
        Test test = method.getAnnotation(Test.class);
        String title = (test != null && !test.description().isEmpty()) ? test.description() : method.getName();
        System.out.println();
        System.out.println("=== " + title + " ===");
        UiPacer.headline(driver, title);
    }

    /**
     * One named step of a test case. Prints "[step] ..." to the Console AND shows it on the page,
     * then waits one beat, so every step is both readable and traceable in the log.
     */
    protected void step(String text) {
        UiPacer.note(driver, text);
    }

    /** A check was made / something was applied: say so and hold long enough to read the screen. */
    protected void showResult(String text) {
        UiPacer.result(driver, text);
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