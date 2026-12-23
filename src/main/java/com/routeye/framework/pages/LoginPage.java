package com.routeye.framework.pages;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.utils.CookieManager;
import com.routeye.framework.utils.PageWaits;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

public class LoginPage extends BasePage {

    private static final String COOKIE_FILE = "src/test/resources/session-cookies.dat";

    private final By usernameField = By.xpath("//input[@placeholder='Username or email address']");
    private final By passwordField = By.xpath("//input[@placeholder='••••••••••••••']");
    private final By submitButton = By.cssSelector("button[type='submit']");

    // Shown instead of logging in when the user is already signed in on the maximum number of devices (5):
    // "User Session Management" lists the open sessions, with Cancel and Logout All at the bottom.
    private final By sessionDialogHeading = By.xpath("//h2[normalize-space()='User Session Management']");
    private final By logoutAllButton = By.xpath("//button[normalize-space()='Logout All']");

    public LoginPage(WebDriver driver) {
        super(driver);
    }

    public LoginPage load() {
        open(ConfigReader.get("base.url") + "/auth/login");
        return this;
    }

    public void login(String username, String password) {
        type(usernameField, username);
        type(passwordField, password);
        click(submitButton);
        handleSessionLimit(username, password);
    }

    /**
     * Automation a logs in many times, so the user soon has the maximum number of sessions open and the app answers
     * Sign in with the "User Session Management" dialog instead of logging in. When that happens: click
     * Logout All (this ends the old sessions), then Sign in again. If the page cleared the username / password
     * meanwhile, they are typed again first. Nothing happens when the login simply goes through.
     */
    private void handleSessionLimit(String username, String password) {
        for (int round = 1; round <= 2; round++) {
            if (!waitForSessionDialogOrLogin(10)) {
                return; // logged in (or still loading) - no session dialog
            }
            System.out.println("[login] session limit reached (User Session Management) - clicking Logout All, then Sign in again");
            clickStep(logoutAllButton, "Session limit reached - click Logout All");
            PageWaits.until(driver, () -> !isShownNow(sessionDialogHeading));

            WebElement user = waitUtils.waitForVisible(usernameField);
            String typed = user.getAttribute("value");
            if (typed == null || typed.isEmpty()) {
                type(usernameField, username);
                type(passwordField, password);
            }
            clickStep(submitButton, "Click Sign in again");
        }
    }

    /** Waits up to this many seconds. True if the session dialog showed up; false if the login page was left first. */
    private boolean waitForSessionDialogOrLogin(int seconds) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            if (isShownNow(sessionDialogHeading)) {
                return true;
            }
            if (!getCurrentUrl().contains("/auth/login")) {
                return false;
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        } while (System.currentTimeMillis() < end);
        return false;
    }

    /**
     * Tries to restore a session saved earlier by SessionCapture (a session a
     * human already authenticated, cookies and all). Falls back to a normal
     * credential login only if no valid saved session is found or it's expired.
     *
     * @return true if the saved session was used, false if it fell back to
     *         a fresh credential login
     */
    public boolean loginUsingSavedSessionOrCredentials(String username, String password) {
        open(ConfigReader.get("base.url")); // must be on the domain before cookies can be added

        boolean cookiesLoaded = CookieManager.loadCookies(driver, COOKIE_FILE);
        if (cookiesLoaded) {
            driver.navigate().refresh();
            if (!getCurrentUrl().contains("/auth/login")) {
                return true; // saved session is still valid, we're already in
            }
            System.out.println("Saved session cookies are expired or invalid - "
                    + "re-run SessionCapture.java to refresh them. Falling back to normal login.");
        }

        load();
        login(username, password);
        return false;
    }
}