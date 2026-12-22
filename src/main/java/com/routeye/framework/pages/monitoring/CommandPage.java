package com.routeye.framework.pages.monitoring;

import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.PageWaits;
import com.routeye.framework.utils.UiPacer;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The command page opened by Send Command in the Asset Details panel:
 * a "Select a command" dropdown (Lock / Unlock / Restart), a Send Command
 * button (disabled until it is allowed) and a Generate Passcode form that
 * asks for the logged-in user's password.
 *
 * Selecting a command and asking for a passcode are safe. sendCommand(...) is the ONE method
 * that sends a REAL command to a REAL device: only the test that is meant to send
 * (AssetDetailsTest.sendUnlockThenLockCommand) calls it.
 */
public class CommandPage extends BasePage {

    // The only <select> on the page that has a LOCK option
    private final By commandSelect = By.xpath("//select[option[@value='LOCK']]");
    private final By sendCommandButton = By.xpath("//button[normalize-space()='Send Command']");
    private final By confirmButton = By.xpath("//button[normalize-space()='Yes, Confirm']");
    private final By cancelButton = By.xpath("//button[normalize-space()='No, Cancel']");
    private final By confirmQuestion =
            By.xpath("//*[contains(normalize-space(text()),'Are you sure you want to send')]");
    private final By generatePasscodeButton = By.xpath("//button[normalize-space()='Generate Passcode']");
    private final By passwordInput = By.cssSelector("input[type='password']");
    private final By generateButton = By.xpath("//button[normalize-space()='Generate']");
    private final By incorrectPasswordMessage =
            By.xpath("//*[contains(normalize-space(text()),'Incorrect password')]");

    public CommandPage(WebDriver driver) {
        super(driver);
    }

    /** True once the command dropdown is showing (waits up to explicit.wait for it to appear). */
    public boolean isOpen() {
        return PageWaits.until(driver, () -> isShownNow(commandSelect));
    }

    /** True if the command dropdown is showing right now. Answers instantly. */
    public boolean isOpenNow() {
        return isShownNow(commandSelect);
    }

    /** Waits at most this many seconds for the command dropdown (a short look, not the full wait). */
    public boolean isOpenWithin(int seconds) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            if (isShownNow(commandSelect)) {
                return true;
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

    /** The dropdown's options as shown, e.g. [Select a command, Lock, Unlock, Restart]. */
    public List<String> commandOptions() {
        List<String> texts = new ArrayList<>();
        for (WebElement option : new Select(waitUtils.waitForVisible(commandSelect)).getOptions()) {
            texts.add(option.getText().trim());
        }
        return texts;
    }

    /** Picks a command by its shown text ("Lock", "Unlock", "Restart"). Does NOT send it. */
    public void selectCommand(String shownText) {
        WebElement dropdown = waitUtils.waitForVisible(commandSelect);
        UiPacer.act(driver, dropdown, "Choose command: " + shownText + " (nothing is sent yet)");
        new Select(dropdown).selectByVisibleText(shownText);
    }

    public boolean isSendCommandEnabled() {
        return waitUtils.waitForVisible(sendCommandButton).isEnabled();
    }

    /**
     * Clicks Send Command, then "Yes, Confirm" in the "Are you sure you want to send the X command
     * to IMEI ...?" dialog - THIS SENDS THE COMMAND TO THE DEVICE.
     *
     * Safety: if the dialog does not name the expected command (e.g. it says Lock when Unlock was
     * chosen) it clicks "No, Cancel" instead and throws.
     *
     * @return the lines of text that appeared after confirming (a success / error message);
     *         empty if nothing new showed up in time
     */
    public List<String> sendCommand(String expectedCommand) {
        clickStep(sendCommandButton, "Click Send Command (" + expectedCommand + ")");
        if (!PageWaits.until(driver, () -> isShownNow(confirmButton))) {
            throw new IllegalStateException("The confirmation dialog did not appear after clicking Send Command");
        }
        String question = driver.findElements(confirmQuestion).isEmpty() ? ""
                : driver.findElements(confirmQuestion).get(0).getText();
        if (!question.toLowerCase().contains(expectedCommand.toLowerCase() + " command")) {
            clickStep(cancelButton, "Wrong command in the dialog - click No, Cancel");
            throw new IllegalStateException("The confirmation dialog asks \"" + question
                    + "\" but the " + expectedCommand + " command was expected - cancelled, nothing sent");
        }
        List<String> before = visibleLines();
        clickStep(confirmButton, "Confirm: \"" + question + "\" - REAL command is sent now");
        return collectMessages(before, 8);
    }

    /**
     * The page first shows a short-lived "Sending..." and later the real result, so watch for a few
     * seconds and keep every new line, stopping early once something other than "...Sending" shows.
     */
    private List<String> collectMessages(List<String> before, int seconds) {
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            seen.addAll(newLinesSince(before));
            boolean finalMessage = seen.stream().anyMatch(line -> {
                String text = line.toLowerCase();
                return !text.contains("sending") && !text.contains("generating");
            });
            if (finalMessage) {
                break;
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        } while (System.currentTimeMillis() < end);
        return new ArrayList<>(seen);
    }

    /** True if the password box is on screen right now (the Generate Passcode form is open). */
    public boolean isPasscodeFormOpen() {
        return isShownNow(passwordInput);
    }

    /**
     * True if a passcode can be requested on this page without opening the command page again:
     * either the password box is already showing or the Generate Passcode button is.
     */
    public boolean canRequestPasscodeNow() {
        return isShownNow(passwordInput) || isShownNow(generatePasscodeButton);
    }

    /**
     * Opens the Generate Passcode form - but only if it is not already open. Clicking the button
     * again on an open form would close it, which matters when a second password (a wrong one,
     * straight after a correct one) is tried on the same page.
     */
    private void openPasscodeForm() {
        if (!isPasscodeFormOpen()) {
            clickStep(generatePasscodeButton, "Open Generate Passcode");
        }
    }

    // The cross (x) button that closes the generated passcode:
    //   <button class="text-gray-400 hover:text-gray-600 transition-colors text-lg leading-none">x</button>
    // The "Select a command to send" panel has a cross of its own in its heading row. Clicking THAT one would
    // close the whole panel, so a cross whose row holds that heading is left alone.
    private static final String FIND_PASSCODE_CROSS =
            "function vis(e){ return !!(e.offsetWidth || e.offsetHeight || e.getClientRects().length); }"
                    + "var crosses = Array.from(document.querySelectorAll('button')).filter(function(b){"
                    + "  return b.textContent.trim() === '\\u00d7' && vis(b); });"
                    + "var mine = crosses.filter(function(b){"
                    + "  var p = b.parentElement; return !(p && /Select a command/i.test(p.textContent)); });"
                    + "return mine.length ? mine[mine.length - 1] : null;";

    /**
     * Clicks the cross (x) that closes the generated passcode, so Generate Passcode can be used again.
     * Returns false if there is no such cross on the page (after waiting up to 5 seconds).
     */
    public boolean closePasscodeWithCross() {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        WebElement cross = null;
        long end = System.currentTimeMillis() + 5000;
        do {
            Object found = js.executeScript(FIND_PASSCODE_CROSS);
            if (found instanceof WebElement) {
                cross = (WebElement) found;
                break;
            }
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        } while (System.currentTimeMillis() < end);
        if (cross == null) {
            return false;
        }
        UiPacer.act(driver, cross, "Click the cross (x) to close the passcode");
        try {
            cross.click();
        } catch (WebDriverException e) {
            js.executeScript("arguments[0].click();", cross);
        }
        return true;
    }

    /**
     * Tries to get the password box on screen on THIS page, for a second request straight after a first one.
     * Returns false if it does not appear within the seconds (the page has moved on / is still busy), so the
     * caller can open the command page again instead of waiting for the full 25 seconds and failing.
     */
    public boolean tryOpenPasscodeForm(int seconds) {
        if (isPasscodeFormOpen()) {
            return true;
        }
        if (!isShownNow(generatePasscodeButton)) {
            return false;
        }
        try {
            WebElement button = driver.findElement(generatePasscodeButton);
            UiPacer.act(driver, button, "Open Generate Passcode");
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", button);
        } catch (RuntimeException e) {
            return false;
        }
        long end = System.currentTimeMillis() + seconds * 1000L;
        do {
            if (isPasscodeFormOpen()) {
                return true;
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

    /** Opens Generate Passcode (if needed), types the password, and clicks Generate. */
    public void requestPasscode(String password) {
        openPasscodeForm();
        enterPassword(password);
        clickStep(generateButton, "Click Generate");
    }

    /**
     * Types into the password box without calling clear(): this box answers clear()
     * with "invalid element state" (it is probably read-only until it is clicked).
     * Click it first, select-all and type; if the text still didn't land, set it the
     * way React expects.
     */
    private void enterPassword(String password) {
        WebElement box = waitUtils.waitForVisible(passwordInput);
        UiPacer.act(driver, box, "Type the password (" + password.length() + " characters, hidden)");
        box.click();
        box.sendKeys(Keys.chord(Keys.CONTROL, "a"), password);
        if (!password.equals(box.getAttribute("value"))) {
            ((JavascriptExecutor) driver).executeScript(
                    "var set = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;"
                            + "set.call(arguments[0], arguments[1]);"
                            + "arguments[0].dispatchEvent(new Event('input', { bubbles: true }));", box, password);
        }
    }

    /** Waits for Send Command to become enabled (it enables once a command is chosen). */
    public boolean waitUntilSendCommandEnabled() {
        return PageWaits.until(driver, this::isSendCommandEnabled);
    }

    /**
     * Opens Generate Passcode, types the password, clicks Generate, and returns the
     * lines of text that appeared on the page afterwards (the passcode, or an error
     * message). Empty if nothing new showed up in time.
     */
    public List<String> generatePasscode(String password) {
        openPasscodeForm();
        enterPassword(password);
        List<String> before = visibleLines();
        clickStep(generateButton, "Click Generate");
        // the page first shows "Generating..." and only later the passcode (or an error): wait for the real answer
        List<String> appeared = collectMessages(before, 15);
        UiPacer.result(driver, "Passcode request answered");
        return appeared;
    }

    /** The visible text of the page, one entry per non-empty line. */
    private List<String> visibleLines() {
        String text = driver.findElement(By.tagName("body")).getText();
        return Arrays.stream(text.split("\\R")).map(String::trim)
                .filter(line -> !line.isEmpty()).collect(Collectors.toList());
    }

    private List<String> newLinesSince(List<String> before) {
        List<String> now = visibleLines();
        now.removeAll(before);
        return now;
    }

    /** True if the "Incorrect password. Please try again" message appears (waits up to explicit.wait). */
    public boolean isIncorrectPasswordMessageShown() {
        boolean shown = PageWaits.until(driver, () -> isShownNow(incorrectPasswordMessage));
        if (shown) {
            UiPacer.result(driver, "\"Incorrect password\" message is showing - as expected");
        }
        return shown;
    }

    /** True if the "Incorrect password" message is on screen right now. Answers instantly. */
    public boolean isIncorrectPasswordMessageShownNow() {
        return isShownNow(incorrectPasswordMessage);
    }
}