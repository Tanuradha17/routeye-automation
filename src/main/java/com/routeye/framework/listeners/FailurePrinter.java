package com.routeye.framework.listeners;

import org.testng.ITestListener;
import org.testng.ITestResult;

/**
 * Prints one clear block to the Console for every test: PASSED or FAILED, with the
 * reason and the first line of our own code involved. Works whatever verbosity the
 * run uses, so a failure is never hidden behind a bare "Failures: 6" summary.
 */
public class FailurePrinter implements ITestListener {

    private static final int MAX_LINES = 30;

    @Override
    public void onTestSuccess(ITestResult result) {
        System.out.println("##### PASSED: " + name(result));
    }

    @Override
    public void onTestFailure(ITestResult result) {
        System.out.println();
        System.out.println("##### FAILED: " + name(result));

        Throwable error = result.getThrowable();
        if (error == null) {
            System.out.println("  (no error message)");
        } else {
            System.out.println("  " + error.getClass().getName());
            String[] lines = String.valueOf(error.getMessage()).split("\\R");
            int printed = 0;
            for (String line : lines) {
                if (isBoilerplate(line)) {
                    continue; // Selenium's Build/System/Driver info adds nothing here
                }
                System.out.println("  " + line);
                if (++printed >= MAX_LINES) {
                    break;
                }
            }
            for (StackTraceElement frame : error.getStackTrace()) {
                if (frame.getClassName().startsWith("com.routeye")) {
                    System.out.println("  at " + frame);
                    break;
                }
            }
        }
        System.out.println("#####");
    }

    private static String name(ITestResult result) {
        return result.getTestClass().getRealClass().getSimpleName() + "." + result.getName();
    }

    private static boolean isBoilerplate(String line) {
        String text = line.trim();
        return text.startsWith("Build info:") || text.startsWith("System info:")
                || text.startsWith("Driver info:") || text.startsWith("Capabilities {")
                || text.startsWith("Session ID:") || text.startsWith("For documentation on this error");
    }
}