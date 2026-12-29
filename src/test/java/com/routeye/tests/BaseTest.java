//package com.routeye.tests;
//
//import com.routeye.framework.config.ConfigReader;
//import com.routeye.framework.core.DriverFactory;
//import com.routeye.framework.pages.LoginPage;
//import com.routeye.framework.utils.UiPacer;
//import org.openqa.selenium.WebDriver;
//import org.testng.annotations.AfterSuite;
//import org.testng.annotations.BeforeMethod;
//import org.testng.annotations.BeforeSuite;
//import org.testng.annotations.Test;
//
//import java.lang.reflect.Method;
//
//public class BaseTest {
//
//    protected static WebDriver driver;
//    private static boolean loggedIn = false;
//
//    @BeforeSuite(alwaysRun = true)
//    public void suiteSetUp() {
//        DriverFactory.initDriver();
//        driver = DriverFactory.getDriver();
//        loggedIn = false;
//    }
//
//    @BeforeMethod(alwaysRun = true)
//    public void ensureDriverReady() {
//        if (driver == null) {
//            DriverFactory.initDriver();
//            driver = DriverFactory.getDriver();
//            loggedIn = false;
//        }
//    }
//
//    /**
//     * Puts the test case's id and name (the @Test description, e.g. "TC_MON_204 | Speed filter ...")
//     * on the banner at the top of the page, so whoever is watching knows which case is running.
//     * Runs after ensureDriverReady (a superclass method runs first); subclasses add their own set-up after it.
//     */
//    @BeforeMethod(alwaysRun = true)
//    public void announceTestCase(Method method) {
//        Test test = method.getAnnotation(Test.class);
//        String title = (test != null && !test.description().isEmpty()) ? test.description() : method.getName();
//        System.out.println();
//        System.out.println("=== " + title + " ===");
//        UiPacer.headline(driver, title);
//    }
//
//    /**
//     * One named step of a test case. Prints "[step] ..." to the Console AND shows it on the page,
//     * then waits one beat, so every step is both readable and traceable in the log.
//     */
//    protected void step(String text) {
//        UiPacer.note(driver, text);
//    }
//
//    /** A check was made / something was applied: say so and hold long enough to read the screen. */
//    protected void showResult(String text) {
//        UiPacer.result(driver, text);
//    }
//
//    protected void ensureLoggedIn() {
//        if (!loggedIn) {
//            new LoginPage(driver).loginUsingSavedSessionOrCredentials(
//                    ConfigReader.get("test.username"), ConfigReader.get("test.password"));
//            loggedIn = true;
//        }
//    }
//
//    @AfterSuite(alwaysRun = true)
//    public void suiteTearDown() {
//        DriverFactory.quitDriver();
//        driver = null;
//        loggedIn = false;
//    }
//}









//
//package com.routeye.tests;
//
//import com.routeye.framework.config.ConfigReader;
//import com.routeye.framework.core.DriverFactory;
//import com.routeye.framework.pages.LoginPage;
//import com.routeye.framework.utils.UiPacer;
//import org.openqa.selenium.WebDriver;
//import org.testng.annotations.AfterClass;
//import org.testng.annotations.BeforeClass;
//import org.testng.annotations.BeforeMethod;
//import org.testng.annotations.Test;
//
//import java.lang.reflect.Method;
//
//public class BaseTest {
//
//    /** One browser per test class (and per thread), so classes can run in parallel. NOT static. */
//    protected WebDriver driver;
//    private boolean loggedIn = false;
//
//    @BeforeClass(alwaysRun = true)
//    public void classSetUp() {
//        DriverFactory.initDriver();
//        driver = DriverFactory.getDriver();
//        loggedIn = false;
//        System.out.println("Browser for " + getClass().getSimpleName()
//                + " | thread " + Thread.currentThread().getName() + " | driver " + driver.hashCode());
//    }
//
//    @BeforeMethod(alwaysRun = true)
//    public void ensureDriverReady() {
//        if (driver == null) {
//            DriverFactory.initDriver();
//            driver = DriverFactory.getDriver();
//            loggedIn = false;
//        }
//    }
//
//    @BeforeMethod(alwaysRun = true)
//    public void announceTestCase(Method method) {
//        Test test = method.getAnnotation(Test.class);
//        String title = (test != null && !test.description().isEmpty()) ? test.description() : method.getName();
//        System.out.println();
//        System.out.println("=== " + title + " ===");
//        UiPacer.headline(driver, title);
//    }
//
//    protected void step(String text) {
//        UiPacer.note(driver, text);
//    }
//
//    protected void showResult(String text) {
//        UiPacer.result(driver, text);
//    }
//
//    protected void ensureLoggedIn() {
//        if (!loggedIn) {
//            new LoginPage(driver).loginUsingSavedSessionOrCredentials(
//                    ConfigReader.get("test.username"), ConfigReader.get("test.password"));
//            loggedIn = true;
//        }
//    }
//
//    @AfterClass(alwaysRun = true)
//    public void classTearDown() {
//        DriverFactory.quitDriver();
//        driver = null;
//        loggedIn = false;
//    }
//}





// New one -----------------------------------------------------------------





package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.core.DriverFactory;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WindowType;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.lang.reflect.Method;
import java.util.concurrent.locks.ReentrantLock;

public class BaseTest {

    /** run.in.tabs=true : ONE browser window, every test class works in its own tab, one class at a time. */
    private static final boolean TABS = Boolean.parseBoolean(ConfigReader.get("run.in.tabs", "false"));
    private static final ReentrantLock TAB_LOCK = new ReentrantLock();
    private static WebDriver sharedWindow;               // the single window used in tabs mode

    protected WebDriver driver;                          // per class in windows mode; the shared window in tabs mode
    private String myTab;                                // this class's tab (tabs mode)
    private boolean loggedIn = false;

    @BeforeClass(alwaysRun = true)
    public void classSetUp() {
        if (TABS) {
            TAB_LOCK.lock();                             // classes take turns: one browser cannot serve two at once
            synchronized (BaseTest.class) {
                if (sharedWindow == null) {
                    DriverFactory.initDriver();
                    sharedWindow = DriverFactory.getDriver();
                }
            }
            driver = sharedWindow;
            myTab = driver.switchTo().newWindow(WindowType.TAB).getWindowHandle();   // this class's own tab
        } else {
            DriverFactory.initDriver();
            driver = DriverFactory.getDriver();
        }
        loggedIn = false;
        System.out.println((TABS ? "Tab" : "Browser") + " for " + getClass().getSimpleName()
                + " | thread " + Thread.currentThread().getName() + " | driver " + driver.hashCode());
    }

    @BeforeMethod(alwaysRun = true)
    public void ensureDriverReady() {
        if (driver == null) {
            DriverFactory.initDriver();
            driver = DriverFactory.getDriver();
            loggedIn = false;
        }
        if (TABS) {
            driver.switchTo().window(myTab);             // make sure we are on this class's tab
        }
    }

<<<<<<< HEAD
    /**
     * If the app logged us out in the middle of the run (the session expired), the browser is back on the
     * login page. Log in again before the next test starts, so one lost session does not make every later
     * test fail or skip. Runs for every test of every class, before the class's own @BeforeMethod set-up.
     * Does nothing before the first login (a login test must be able to start on the login page).
     */
    @BeforeMethod(alwaysRun = true)
    public void recoverLostSession() {
        if (loggedIn && sessionLost()) {
            System.out.println("[session] the app logged us out - logging in again before the next test");
            loggedIn = false;
            ensureLoggedIn();
        }
    }

    /** True when the browser is on the login page. */
    private boolean sessionLost() {
        try {
            String url = driver.getCurrentUrl().toLowerCase();
            return url.contains("/auth/login") || url.endsWith("/login") || url.contains("/login?");
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Puts the test case's id and name (the @Test description, e.g. "TC_MON_204 | Speed filter ...")
     * on the banner at the top of the page, so whoever is watching knows which case is running.
     * Runs after ensureDriverReady (a superclass method runs first); subclasses add their own set-up after it.
     */
=======
>>>>>>> branch 'main' of https://github.com/Tanuradha17/routeye-automation
    @BeforeMethod(alwaysRun = true)
    public void announceTestCase(Method method) {
        Test test = method.getAnnotation(Test.class);
        String title = (test != null && !test.description().isEmpty()) ? test.description() : method.getName();
        System.out.println();
        System.out.println("=== " + title + " ===");
        UiPacer.headline(driver, title);
    }

    protected void step(String text) {
        UiPacer.note(driver, text);
    }

    protected void showResult(String text) {
        UiPacer.result(driver, text);
    }

    /** Logs in the first time, and again whenever the session has been lost. */
    protected void ensureLoggedIn() {
        if (loggedIn && sessionLost()) {
            System.out.println("[session] logged out - logging in again");
            loggedIn = false;
        }
        if (!loggedIn) {
            new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                    ConfigReader.get("test.username"), ConfigReader.get("test.password"));
            loggedIn = true;
        }
    }

    @AfterClass(alwaysRun = true)
    public void classTearDown() {
        if (TABS) {
            try {
                driver.switchTo().window(myTab);
                driver.close();                          // close only this class's tab
                for (String handle : driver.getWindowHandles()) {
                    driver.switchTo().window(handle);    // land on a tab that is still open
                    break;
                }
            } catch (RuntimeException ignored) {
                // tab already gone
            } finally {
                if (TAB_LOCK.isHeldByCurrentThread()) {
                    TAB_LOCK.unlock();
                }
            }
        } else {
            DriverFactory.quitDriver();
        }
        driver = null;
        loggedIn = false;
    }

    @AfterSuite(alwaysRun = true)
    public void suiteTearDown() {
        if (sharedWindow != null) {
            DriverFactory.quitDriver();                  // closes the one window at the very end
            sharedWindow = null;
        }
    }
}




