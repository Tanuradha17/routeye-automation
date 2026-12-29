//package com.routeye.framework.utils;
//
//import com.routeye.framework.config.ConfigReader;
//import org.openqa.selenium.JavascriptExecutor;
//import org.openqa.selenium.WebDriver;
//import org.openqa.selenium.WebElement;
//import org.testng.Reporter;
//
///**
// * One place that decides HOW FAST the tests move and HOW CLEARLY they show what they are doing.
// *
// * Why it exists: without it some steps ran faster than a person can read, while others sat
// * silently for 20 seconds. Now every user-visible action follows the same rhythm:
// *
// *   1. act(...)    show what is about to happen (banner on the page + red box round the element),
// *                  wait one "beat" (ui.step.delay.ms), then the caller clicks / types
// *   2. result(...) after something was applied (Save, a chip click...), hold for ui.result.hold.ms
// *                  so the refreshed list can actually be read
// *   3. watch(...)  deliberately stay on a page (Live Tracking, Trackplay) so it can be seen
// *
// * The banner at the top of the map names the test case (headline) and the current step.
// * It is drawn with CSS pseudo-elements, so it is NOT part of the page's text: code that reads
// * the page text (pagination "1-10 of 41", "new lines since...") is never confused by it.
// * The banner and the red box ignore the mouse, so they never block a click.
// *
// * config.properties (all optional):
// *   ui.demo.mode=true        false = no pauses, no banner (fast CI run). Defaults to false when headless.
// *   ui.step.delay.ms=700     one beat before each click / typing
// *   ui.result.hold.ms=2000   how long to hold after a result (Save applied, list refreshed)
// *   ui.watch.ms=5000         how long "watch" stays on Live Tracking / Trackplay
// *   ui.highlight=true        red box round the element about to be used
// *   ui.banner=true           the on-page banner
// * Any of them can also be given on the command line, e.g.  -Dui.demo.mode=false
// */
//public final class UiPacer {
//
//    private static final ThreadLocal<String> HEADLINE = ThreadLocal.withInitial(() -> "");
//
//    private UiPacer() {
//    }
//
//    // ------------------------------------------------------------------ settings
//
//    public static boolean demoMode() {
//        boolean headless = Boolean.parseBoolean(ConfigReader.get("headless", "false"));
//        return Boolean.parseBoolean(ConfigReader.get("ui.demo.mode", headless ? "false" : "true"));
//    }
//
//    private static long millis(String key, long demoDefault) {
//        if (!demoMode()) {
//            return 0;
//        }
//        try {
//            return Long.parseLong(ConfigReader.get(key, String.valueOf(demoDefault)).trim());
//        } catch (NumberFormatException e) {
//            return demoDefault;
//        }
//    }
//
//    private static boolean flag(String key) {
//        return demoMode() && Boolean.parseBoolean(ConfigReader.get(key, "true"));
//    }
//
//    // ------------------------------------------------------------------ the three kinds of pause
//
//    /** About to click / type on this element: name it, box it, wait one beat. */
//    public static void act(WebDriver driver, WebElement element, String text) {
//        log("[step] " + text);
//        if (flag("ui.highlight") && element != null) {
//            highlight(driver, element);
//        }
//        show(driver, text);
//        sleep(millis("ui.step.delay.ms", 700));
//    }
//
//    /** A step with no element to point at (choosing a value, a pure check): name it, wait one beat. */
//    public static void note(WebDriver driver, String text) {
//        log("[step] " + text);
//        show(driver, text);
//        sleep(millis("ui.step.delay.ms", 700));
//    }
//
//    /** Something was applied: say so and hold long enough for the refreshed screen to be read. */
//    public static void result(WebDriver driver, String text) {
//        log("[result] " + text);
//        show(driver, text);
//        sleep(millis("ui.result.hold.ms", 2000));
//    }
//
//    /**
//     * Stay on the current page on purpose (Live Tracking, Trackplay drawing a track).
//     * Full length in demo mode; only a short moment in a fast run.
//     */
//    public static void watch(WebDriver driver, String text, long demoMillis) {
//        log("[watch] " + text);
//        show(driver, text);
//        long configured = millis("ui.watch.ms", demoMillis);
//        sleep(demoMode() ? Math.max(configured, 0) : 500);
//    }
//
//    /**
//     * A wait the TEST NEEDS (a device still has a command queued, a device needs a moment to settle).
//     * Unlike watch(...), it is always the full length, demo mode or not - it is not there for a viewer.
//     */
//    public static void waitFor(WebDriver driver, String text, long millis) {
//        log("[wait] " + text + " (" + millis / 1000 + "s)");
//        show(driver, text);
//        sleep(millis);
//    }
//
//    // ------------------------------------------------------------------ banner
//
//    /** Sets the big line of the banner (normally the test case id and name) for this thread. */
//    public static void headline(WebDriver driver, String text) {
//        HEADLINE.set(text == null ? "" : text);
//        if (driver != null) {
//            show(driver, "");
//        }
//    }
//
//    /** Draws / updates the banner. Silently does nothing if the page cannot take it. */
//    private static void show(WebDriver driver, String detail) {
//        if (driver == null || !flag("ui.banner")) {
//            return;
//        }
//        try {
//            ((JavascriptExecutor) driver).executeScript(BANNER_JS, HEADLINE.get(), detail == null ? "" : detail);
//        } catch (RuntimeException e) {
//            // a page that cannot run scripts (browser error page, closing window) - nothing to show on it
//        }
//    }
//
//    private static void highlight(WebDriver driver, WebElement element) {
//        try {
//            ((JavascriptExecutor) driver).executeScript(HIGHLIGHT_JS, element);
//        } catch (RuntimeException e) {
//            // element went stale or page cannot take it - the click itself still happens
//        }
//    }
//
//    /** Prints to the Console AND adds the line to TestNG's own report (test-output/index.html, "Reporter output"). */
//    private static void log(String line) {
//        System.out.println(line);
//        Reporter.log(line, false);
//    }
//
//    private static void sleep(long millis) {
//        if (millis <= 0) {
//            return;
//        }
//        try {
//            Thread.sleep(millis);
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//        }
//    }
//
//    // Text lives in data-* attributes and is drawn by ::before / ::after, so it is not page text.
//    private static final String BANNER_JS =
//            "var head = arguments[0], detail = arguments[1];"
//                    + "if (!document.getElementById('qa-banner-style')) {"
//                    + "  var st = document.createElement('style'); st.id = 'qa-banner-style';"
//                    + "  st.textContent = '#qa-banner{position:fixed;top:76px;left:480px;z-index:2147483647;"
//                    + "pointer-events:none;max-width:460px;padding:10px 16px;border-radius:12px;"
//                    + "background:rgba(20,30,70,.93);color:#fff;font:600 14px/1.35 Segoe UI,Arial,sans-serif;"
//                    + "box-shadow:0 6px 24px rgba(0,0,0,.35);border-left:5px solid #ff9f1c}"
//                    + "#qa-banner::before{content:attr(data-head);display:block;font-size:11px;"
//                    + "letter-spacing:.06em;text-transform:uppercase;color:#9fc0ff;margin-bottom:3px}"
//                    + "#qa-banner::after{content:attr(data-detail);display:block}';"
//                    + "  document.head.appendChild(st);"
//                    + "}"
//                    + "var b = document.getElementById('qa-banner');"
//                    + "if (!b) { b = document.createElement('div'); b.id = 'qa-banner'; document.body.appendChild(b); }"
//                    + "b.setAttribute('data-head', head); b.setAttribute('data-detail', detail);";
//
//    private static final String HIGHLIGHT_JS =
//            "var el = arguments[0]; var r = el.getBoundingClientRect();"
//                    + "var h = document.getElementById('qa-highlight');"
//                    + "if (!h) { h = document.createElement('div'); h.id = 'qa-highlight';"
//                    + "  h.style.cssText = 'position:fixed;z-index:2147483646;pointer-events:none;"
//                    + "border:3px solid #ff3b30;border-radius:8px;box-shadow:0 0 0 4px rgba(255,59,48,.25)';"
//                    + "  document.body.appendChild(h); }"
//                    + "h.style.left = (r.left - 4) + 'px'; h.style.top = (r.top - 4) + 'px';"
//                    + "h.style.width = (r.width + 8) + 'px'; h.style.height = (r.height + 8) + 'px';"
//                    + "h.style.display = 'block';"
//                    + "clearTimeout(window.__qaHl); window.__qaHl = setTimeout(function(){ h.style.display = 'none'; }, 1500);";
//}




// New changes are below




//package com.routeye.framework.utils;
//
//import com.routeye.framework.config.ConfigReader;
//import org.openqa.selenium.JavascriptExecutor;
//import org.openqa.selenium.WebDriver;
//import org.openqa.selenium.WebElement;
//import org.testng.Reporter;
//
///**
// * One place that decides HOW FAST the tests move and HOW CLEARLY they show what they are doing.
// *
// * Why it exists: without it some steps ran faster than a person can read, while others sat
// * silently for 20 seconds. Now every user-visible action follows the same rhythm:
// *
// *   1. act(...)    show what is about to happen (banner on the page + red box round the element),
// *                  wait one "beat" (ui.step.delay.ms), then the caller clicks / types
// *   2. result(...) after something was applied (Save, a chip click...), hold for ui.result.hold.ms
// *                  so the refreshed list can actually be read
// *   3. watch(...)  deliberately stay on a page (Live Tracking, Trackplay) so it can be seen
// *
// * The banner at the top of the map names the test case (headline) and the current step.
// * It is drawn with CSS pseudo-elements, so it is NOT part of the page's text: code that reads
// * the page text (pagination "1-10 of 41", "new lines since...") is never confused by it.
// * The banner and the red box ignore the mouse, so they never block a click.
// *
// * config.properties (all optional):
// *   ui.demo.mode=true        false = no pauses, no banner (fast CI run). Defaults to false when headless.
// *   ui.step.delay.ms=700     one beat before each click / typing
// *   ui.result.hold.ms=2000   how long to hold after a result (Save applied, list refreshed)
// *   ui.watch.ms=5000         how long "watch" stays on Live Tracking / Trackplay
// *   ui.highlight=true        red box round the element about to be used
// *   ui.banner=true           the on-page banner
// * Any of them can also be given on the command line, e.g.  -Dui.demo.mode=false
// */
//public final class UiPacer {
//
//    private static final ThreadLocal<String> HEADLINE = ThreadLocal.withInitial(() -> "");
//
//    private UiPacer() {
//    }
//
//    // ------------------------------------------------------------------ settings
//
//    public static boolean demoMode() {
//        boolean headless = Boolean.parseBoolean(ConfigReader.get("headless", "false"));
//        return Boolean.parseBoolean(ConfigReader.get("ui.demo.mode", headless ? "false" : "true"));
//    }
//
//    private static long millis(String key, long demoDefault) {
//        if (!demoMode()) {
//            return 0;
//        }
//        try {
//            return Long.parseLong(ConfigReader.get(key, String.valueOf(demoDefault)).trim());
//        } catch (NumberFormatException e) {
//            return demoDefault;
//        }
//    }
//
//    private static boolean flag(String key) {
//        return demoMode() && Boolean.parseBoolean(ConfigReader.get(key, "true"));
//    }
//
//    // ------------------------------------------------------------------ the three kinds of pause
//
//    /** About to click / type on this element: name it, box it, wait one beat. */
//    public static void act(WebDriver driver, WebElement element, String text) {
//        log("[step] " + text);
//        if (flag("ui.highlight") && element != null) {
//            highlight(driver, element);
//        }
//        show(driver, text);
//        sleep(millis("ui.step.delay.ms", 700));
//    }
//
//    /** A step with no element to point at (choosing a value, a pure check): name it, wait one beat. */
//    public static void note(WebDriver driver, String text) {
//        log("[step] " + text);
//        show(driver, text);
//        sleep(millis("ui.step.delay.ms", 700));
//    }
//
//    /**
//     * Same as act(...) - red box round the element and the step on the banner - but with NO pause.
//     * For steps that repeat inside a loop (every value of a filter list, every page size), where a
//     * beat per step would make the test crawl.
//     */
//    public static void mark(WebDriver driver, WebElement element, String text) {
//        log("[step] " + text);
//        if (flag("ui.highlight") && element != null) {
//            highlight(driver, element);
//        }
//        show(driver, text);
//    }
//
//    /** Something was applied: say so and hold long enough for the refreshed screen to be read. */
//    public static void result(WebDriver driver, String text) {
//        log("[result] " + text);
//        show(driver, text);
//        sleep(millis("ui.result.hold.ms", 2000));
//    }
//
//    /**
//     * Stay on the current page on purpose (Live Tracking, Trackplay drawing a track).
//     * Full length in demo mode; only a short moment in a fast run.
//     */
//    public static void watch(WebDriver driver, String text, long demoMillis) {
//        log("[watch] " + text);
//        show(driver, text);
//        long configured = millis("ui.watch.ms", demoMillis);
//        sleep(demoMode() ? Math.max(configured, 0) : 500);
//    }
//
//    /**
//     * A wait the TEST NEEDS (a device still has a command queued, a device needs a moment to settle).
//     * Unlike watch(...), it is always the full length, demo mode or not - it is not there for a viewer.
//     */
//    public static void waitFor(WebDriver driver, String text, long millis) {
//        log("[wait] " + text + " (" + millis / 1000 + "s)");
//        show(driver, text);
//        sleep(millis);
//    }
//
//    // ------------------------------------------------------------------ banner
//
//    /** Sets the big line of the banner (normally the test case id and name) for this thread. */
//    public static void headline(WebDriver driver, String text) {
//        HEADLINE.set(text == null ? "" : text);
//        if (driver != null) {
//            show(driver, "");
//        }
//    }
//
//    /** Draws / updates the banner. Silently does nothing if the page cannot take it. */
//    private static void show(WebDriver driver, String detail) {
//        if (driver == null || !flag("ui.banner")) {
//            return;
//        }
//        try {
//            ((JavascriptExecutor) driver).executeScript(BANNER_JS, HEADLINE.get(), detail == null ? "" : detail);
//        } catch (RuntimeException e) {
//            // a page that cannot run scripts (browser error page, closing window) - nothing to show on it
//        }
//    }
//
//    private static void highlight(WebDriver driver, WebElement element) {
//        try {
//            ((JavascriptExecutor) driver).executeScript(HIGHLIGHT_JS, element);
//        } catch (RuntimeException e) {
//            // element went stale or page cannot take it - the click itself still happens
//        }
//    }
//
//    /** Prints to the Console AND adds the line to TestNG's own report (test-output/index.html, "Reporter output"). */
//    private static void log(String line) {
//        System.out.println(line);
//        Reporter.log(line, false);
//    }
//
//    private static void sleep(long millis) {
//        if (millis <= 0) {
//            return;
//        }
//        try {
//            Thread.sleep(millis);
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//        }
//    }
//
//    // Text lives in data-* attributes and is drawn by ::before / ::after, so it is not page text.
//    private static final String BANNER_JS =
//            "var head = arguments[0], detail = arguments[1];"
//                    + "if (!document.getElementById('qa-banner-style')) {"
//                    + "  var st = document.createElement('style'); st.id = 'qa-banner-style';"
//                    + "  st.textContent = '#qa-banner{position:fixed;top:76px;left:480px;z-index:2147483647;"
//                    + "pointer-events:none;max-width:460px;padding:10px 16px;border-radius:12px;"
//                    + "background:rgba(20,30,70,.93);color:#fff;font:600 14px/1.35 Segoe UI,Arial,sans-serif;"
//                    + "box-shadow:0 6px 24px rgba(0,0,0,.35);border-left:5px solid #ff9f1c}"
//                    + "#qa-banner::before{content:attr(data-head);display:block;font-size:11px;"
//                    + "letter-spacing:.06em;text-transform:uppercase;color:#9fc0ff;margin-bottom:3px}"
//                    + "#qa-banner::after{content:attr(data-detail);display:block}';"
//                    + "  document.head.appendChild(st);"
//                    + "}"
//                    + "var b = document.getElementById('qa-banner');"
//                    + "if (!b) { b = document.createElement('div'); b.id = 'qa-banner'; document.body.appendChild(b); }"
//                    + "b.setAttribute('data-head', head); b.setAttribute('data-detail', detail);";
//
//    private static final String HIGHLIGHT_JS =
//            "var el = arguments[0]; var r = el.getBoundingClientRect();"
//                    + "var h = document.getElementById('qa-highlight');"
//                    + "if (!h) { h = document.createElement('div'); h.id = 'qa-highlight';"
//                    + "  h.style.cssText = 'position:fixed;z-index:2147483646;pointer-events:none;"
//                    + "border:3px solid #ff3b30;border-radius:8px;box-shadow:0 0 0 4px rgba(255,59,48,.25)';"
//                    + "  document.body.appendChild(h); }"
//                    + "h.style.left = (r.left - 4) + 'px'; h.style.top = (r.top - 4) + 'px';"
//                    + "h.style.width = (r.width + 8) + 'px'; h.style.height = (r.height + 8) + 'px';"
//                    + "h.style.display = 'block';"
//                    + "clearTimeout(window.__qaHl); window.__qaHl = setTimeout(function(){ h.style.display = 'none'; }, 1500);";
//
//	
//}


// New changes are here 





package com.routeye.framework.utils;

import com.routeye.framework.config.ConfigReader;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.Reporter;

/**
 * One place that decides HOW FAST the tests move and HOW CLEARLY they show what they are doing.
 *
 * Why it exists: without it some steps ran faster than a person can read, while others sat
 * silently for 20 seconds. Now every user-visible action follows the same rhythm:
 *
 *   1. act(...)    show what is about to happen (banner on the page + red box round the element),
 *                  wait one "beat" (ui.step.delay.ms), then the caller clicks / types
 *   2. result(...) after something was applied (Save, a chip click...), hold for ui.result.hold.ms
 *                  so the refreshed list can actually be read
 *   3. watch(...)  deliberately stay on a page (Live Tracking, Trackplay) so it can be seen
 *
 * The banner at the top of the map names the test case (headline) and the current step.
 * It is drawn with CSS pseudo-elements, so it is NOT part of the page's text: code that reads
 * the page text (pagination "1-10 of 41", "new lines since...") is never confused by it.
 * The banner and the red box ignore the mouse, so they never block a click.
 *
 * config.properties (all optional):
 *   ui.demo.mode=true        false = no pauses, no banner (fast CI run). Defaults to false when headless.
 *   ui.step.delay.ms=700     one beat before each click / typing
 *   ui.result.hold.ms=2000   how long to hold after a result (Save applied, list refreshed)
 *   ui.watch.ms=5000         how long "watch" stays on Live Tracking / Trackplay
 *   ui.highlight=true        red box round the element about to be used
 *   ui.banner=true           the on-page banner
 * Any of them can also be given on the command line, e.g.  -Dui.demo.mode=false
 */
public final class UiPacer {

    private static final ThreadLocal<String> HEADLINE = ThreadLocal.withInitial(() -> "");

    private UiPacer() {
    }

    // ------------------------------------------------------------------ settings

    public static boolean demoMode() {
        boolean headless = Boolean.parseBoolean(ConfigReader.get("headless", "false"));
        return Boolean.parseBoolean(ConfigReader.get("ui.demo.mode", headless ? "false" : "true"));
    }

    private static long millis(String key, long demoDefault) {
        if (!demoMode()) {
            return 0;
        }
        try {
            return Long.parseLong(ConfigReader.get(key, String.valueOf(demoDefault)).trim());
        } catch (NumberFormatException e) {
            return demoDefault;
        }
    }

    private static boolean flag(String key) {
        return demoMode() && Boolean.parseBoolean(ConfigReader.get(key, "true"));
    }

    // ------------------------------------------------------------------ the three kinds of pause

    /** About to click / type on this element: name it, box it, wait one beat. */
    public static void act(WebDriver driver, WebElement element, String text) {
        log("[step] " + text);
        if (flag("ui.highlight") && element != null) {
            highlight(driver, element);
        }
        show(driver, text);
        sleep(millis("ui.step.delay.ms", 700));
    }

    /** A step with no element to point at (choosing a value, a pure check): name it, wait one beat. */
    public static void note(WebDriver driver, String text) {
        log("[step] " + text);
        show(driver, text);
        sleep(millis("ui.step.delay.ms", 700));
    }

    /**
     * Same as act(...) - red box round the element and the step on the banner - but with NO pause.
     * For steps that repeat inside a loop (every value of a filter list, every page size), where a
     * beat per step would make the test crawl.
     */
    public static void mark(WebDriver driver, WebElement element, String text) {
        log("[step] " + text);
        if (flag("ui.highlight") && element != null) {
            highlight(driver, element);
        }
        show(driver, text);
    }

    /** Something was applied: say so and hold long enough for the refreshed screen to be read. */
    public static void result(WebDriver driver, String text) {
        log("[result] " + text);
        show(driver, text);
        sleep(millis("ui.result.hold.ms", 2000));
    }

    /**
     * Stay on the current page on purpose (Live Tracking, Trackplay drawing a track).
     * Full length in demo mode; only a short moment in a fast run.
     */
    public static void watch(WebDriver driver, String text, long demoMillis) {
        log("[watch] " + text);
        show(driver, text);
        long configured = millis("ui.watch.ms", demoMillis);
        sleep(demoMode() ? Math.max(configured, 0) : 500);
    }

    /**
     * A wait the TEST NEEDS (a device still has a command queued, a device needs a moment to settle).
     * Unlike watch(...), it is always the full length, demo mode or not - it is not there for a viewer.
     */
    public static void waitFor(WebDriver driver, String text, long millis) {
        log("[wait] " + text + " (" + millis / 1000 + "s)");
        show(driver, text);
        sleep(millis);
    }

    // ------------------------------------------------------------------ banner

    /** Sets the big line of the banner (normally the test case id and name) for this thread. */
    public static void headline(WebDriver driver, String text) {
        HEADLINE.set(text == null ? "" : text);
        if (driver != null) {
            show(driver, "");
        }
    }

    /** Draws / updates the banner. Silently does nothing if the page cannot take it. */
    private static void show(WebDriver driver, String detail) {
        if (driver == null || !flag("ui.banner")) {
            return;
        }
        try {
            ((JavascriptExecutor) driver).executeScript(BANNER_JS, HEADLINE.get(), detail == null ? "" : detail);
        } catch (RuntimeException e) {
            // a page that cannot run scripts (browser error page, closing window) - nothing to show on it
        }
    }

    private static void highlight(WebDriver driver, WebElement element) {
        try {
            ((JavascriptExecutor) driver).executeScript(HIGHLIGHT_JS, element);
        } catch (RuntimeException e) {
            // element went stale or page cannot take it - the click itself still happens
        }
    }

    /** Prints to the Console AND adds the line to TestNG's own report (test-output/index.html, "Reporter output"). */
    private static void log(String line) {
        System.out.println(line);
        Reporter.log(line, false);
    }

    private static void sleep(long millis) {
        if (millis <= 0) {
            return;
        }
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Text lives in data-* attributes and is drawn by ::before / ::after, so it is not page text.
    private static final String BANNER_JS =
            "var head = arguments[0], detail = arguments[1];"
                    + "if (!document.getElementById('qa-banner-style')) {"
                    + "  var st = document.createElement('style'); st.id = 'qa-banner-style';"
                    + "  st.textContent = '#qa-banner{position:fixed;top:76px;left:480px;z-index:2147483647;"
                    + "pointer-events:none;max-width:460px;padding:10px 16px;border-radius:12px;"
                    + "background:rgba(20,30,70,.93);color:#fff;font:600 14px/1.35 Segoe UI,Arial,sans-serif;"
                    + "box-shadow:0 6px 24px rgba(0,0,0,.35);border-left:5px solid #ff9f1c}"
                    + "#qa-banner::before{content:attr(data-head);display:block;font-size:11px;"
                    + "letter-spacing:.06em;text-transform:uppercase;color:#9fc0ff;margin-bottom:3px}"
                    + "#qa-banner::after{content:attr(data-detail);display:block}';"
                    + "  document.head.appendChild(st);"
                    + "}"
                    + "var b = document.getElementById('qa-banner');"
                    + "if (!b) { b = document.createElement('div'); b.id = 'qa-banner'; document.body.appendChild(b); }"
                    + "b.setAttribute('data-head', head); b.setAttribute('data-detail', detail);";

    private static final String HIGHLIGHT_JS =
            "var el = arguments[0];"
                    + "try { el.scrollIntoView({block:'center', inline:'center', behavior:'instant'}); }"
                    + "catch (e) { el.scrollIntoView(true); }"
                    + "var r = el.getBoundingClientRect();"
                    + "var h = document.getElementById('qa-highlight');"
                    + "if (!h) { h = document.createElement('div'); h.id = 'qa-highlight';"
                    + "  h.style.cssText = 'position:fixed;z-index:2147483646;pointer-events:none;"
                    + "border:3px solid #ff3b30;border-radius:8px;box-shadow:0 0 0 4px rgba(255,59,48,.25)';"
                    + "  document.body.appendChild(h); }"
                    + "h.style.left = (r.left - 4) + 'px'; h.style.top = (r.top - 4) + 'px';"
                    + "h.style.width = (r.width + 8) + 'px'; h.style.height = (r.height + 8) + 'px';"
                    + "h.style.display = 'block';"
                    + "clearTimeout(window.__qaHl); window.__qaHl = setTimeout(function(){ h.style.display = 'none'; }, 1500);";
}