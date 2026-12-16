package com.routeye.framework.pages.monitoring;

import com.routeye.framework.pages.BasePage;
import com.routeye.framework.utils.PageWaits;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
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

    /** True once the command dropdown is showing. */
    public boolean isOpen() {
        return isDisplayed(commandSelect);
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
        new Select(waitUtils.waitForVisible(commandSelect)).selectByVisibleText(shownText);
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
        click(sendCommandButton);
        if (!PageWaits.until(driver, () -> isDisplayed(confirmButton))) {
            throw new IllegalStateException("The confirmation dialog did not appear after clicking Send Command");
        }
        String question = driver.findElements(confirmQuestion).isEmpty() ? ""
                : driver.findElements(confirmQuestion).get(0).getText();
        if (!question.toLowerCase().contains(expectedCommand.toLowerCase() + " command")) {
            click(cancelButton);
            throw new IllegalStateException("The confirmation dialog asks \"" + question
                    + "\" but the " + expectedCommand + " command was expected - cancelled, nothing sent");
        }
        List<String> before = visibleLines();
        click(confirmButton);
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
            boolean finalMessage = seen.stream().anyMatch(line -> !line.toLowerCase().contains("sending"));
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

    /** Opens Generate Passcode, types the password, and clicks Generate. */
    public void requestPasscode(String password) {
        click(generatePasscodeButton);
        enterPassword(password);
        click(generateButton);
    }

    /**
     * Types into the password box without calling clear(): this box answers clear()
     * with "invalid element state" (it is probably read-only until it is clicked).
     * Click it first, select-all and type; if the text still didn't land, set it the
     * way React expects.
     */
    private void enterPassword(String password) {
        WebElement box = waitUtils.waitForVisible(passwordInput);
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
        click(generatePasscodeButton);
        enterPassword(password);
        List<String> before = visibleLines();
        click(generateButton);
        PageWaits.until(driver, () -> !newLinesSince(before).isEmpty());
        return newLinesSince(before);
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

    /** True if the "Incorrect password. Please try again" message appeared. */
    public boolean isIncorrectPasswordMessageShown() {
        return isDisplayed(incorrectPasswordMessage);
    }
}