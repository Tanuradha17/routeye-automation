package com.routeye.framework.core;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.utils.DownloadUtils;
import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Creates and tears down WebDriver instances.
 * Uses ThreadLocal so tests can run in parallel (TestNG parallel="methods"/"classes")
 * without one thread's driver leaking into another's.
 */
public class DriverFactory {

    private static final ThreadLocal<WebDriver> driverThreadLocal = new ThreadLocal<>();

    private DriverFactory() {
    }

    public static WebDriver getDriver() {
        if (driverThreadLocal.get() == null) {
            initDriver();
        }
        return driverThreadLocal.get();
    }

    public static void initDriver() {
        String browser = ConfigReader.get("browser", "chrome").toLowerCase();
        boolean headless = ConfigReader.getBoolean("headless");
        WebDriver driver;

        switch (browser) {
            case "firefox" -> {
                WebDriverManager.firefoxdriver().setup();
                FirefoxOptions options = new FirefoxOptions();
                if (headless) options.addArguments("-headless");
                driver = new FirefoxDriver(options);
            }
            case "edge" -> {
                WebDriverManager.edgedriver().setup();
                EdgeOptions options = new EdgeOptions();
                if (headless) options.addArguments("headless=new");
                driver = new EdgeDriver(options);
            }
            default -> {
                WebDriverManager.chromedriver().setup();
                ChromeOptions options = new ChromeOptions();
                options.addArguments("--remote-allow-origins=*");
                options.addArguments("--disable-notifications");
                options.addArguments("--start-maximized");

                // Keep Chrome at full speed even if another window covers it -
                // otherwise Chrome throttles the page and clicks/exports lag
                options.addArguments("--disable-backgrounding-occluded-windows");
                options.addArguments("--disable-renderer-backgrounding");
                options.addArguments("--disable-background-timer-throttling");
                options.addArguments("--disable-features=CalculateNativeWinOcclusion");
                options.addArguments("--disable-blink-features=AutomationControlled");
                if (headless) options.addArguments("--headless=new");

                // Reduce Selenium detection
                options.setExperimentalOption("excludeSwitches", new String[]{"enable-automation"});
                options.setExperimentalOption("useAutomationExtension", false);

                // Suppress "Save password?" / leak-detection popups that otherwise
                // interrupt the flow right after a login test submits credentials
                Map<String, Object> prefs = new HashMap<>();
                prefs.put("credentials_enable_service", false);
                prefs.put("profile.password_manager_enabled", false);
                prefs.put("profile.password_manager_leak_detection", false);

                // Downloads (Client export CSV/PDF): one known folder, no prompt,
                // PDFs download instead of opening, several downloads allowed
                prefs.put("download.default_directory", DownloadUtils.dir().toString());
                prefs.put("download.prompt_for_download", false);
                prefs.put("download.directory_upgrade", true);
                prefs.put("plugins.always_open_pdf_externally", true);
                prefs.put("safebrowsing.enabled", true);
                prefs.put("profile.default_content_setting_values.automatic_downloads", 1);
                options.setExperimentalOption("prefs", prefs);

                driver = new ChromeDriver(options);
                ((ChromeDriver) driver).executeScript(
                        "Object.defineProperty(navigator, 'webdriver', {get: () => undefined})");
            }
        }

        driver.manage().timeouts().implicitlyWait(
                Duration.ofSeconds(ConfigReader.getInt("implicit.wait")));
        driver.manage().timeouts().pageLoadTimeout(
                Duration.ofSeconds(ConfigReader.getInt("pageload.timeout")));

        driverThreadLocal.set(driver);
    }

    public static void quitDriver() {
        WebDriver driver = driverThreadLocal.get();
        if (driver != null) {
            driver.quit();
            driverThreadLocal.remove();
        }
    }
}