package com.routeye.framework.listeners;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.core.DriverFactory;
import com.routeye.framework.utils.ScreenshotUtil;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Wire this up in testng.xml under <listeners>. It:
 *  - starts/flushes a single ExtentReports HTML report for the whole run
 *  - creates one ExtentTest entry per @Test method
 *  - captures & attaches a screenshot automatically when a test fails
 */
public class TestListener implements ITestListener {

    private static ExtentReports extent;
    private static final Map<ITestResult, ExtentTest> testMap = new ConcurrentHashMap<>();

    private static synchronized ExtentReports getExtent() {
        if (extent == null) {
            String path = ConfigReader.get("report.path", "test-output/ExtentReport.html");
            ExtentSparkReporter spark = new ExtentSparkReporter(path);
            spark.config().setDocumentTitle("Routeye Automation Report");
            spark.config().setReportName("Routeye - Regression Run");
            extent = new ExtentReports();
            extent.attachReporter(spark);
        }
        return extent;
    }

    @Override
    public void onStart(ITestContext context) {
        getExtent();
    }

    /**
     * The name shown in the report: the test case id and title from @Test(description = ...) when there is
     * one (e.g. "TC_MON_203 | Speed filter ..."), otherwise the method name. A data-driven case shows the
     * row it ran with, e.g. "... [Less than]", so every run of it is told apart.
     */
    private static String reportName(ITestResult result) {
        String name = result.getMethod().getDescription();
        if (name == null || name.isBlank()) {
            name = result.getMethod().getMethodName();
        }
        Object[] parameters = result.getParameters();
        if (parameters != null && parameters.length > 0) {
            name += " " + Arrays.toString(parameters);
        }
        return name;
    }

    /** The report entry of this test; creates one if the test was skipped before it ever started. */
    private static ExtentTest currentTest(ITestResult result) {
        return testMap.computeIfAbsent(result, r -> getExtent().createTest(reportName(r)));
    }

    @Override
    public void onTestStart(ITestResult result) {
        ExtentTest test = getExtent().createTest(reportName(result));
        testMap.put(result, test);
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        currentTest(result).log(Status.PASS, "Test passed");
    }

    @Override
    public void onTestFailure(ITestResult result) {
        ExtentTest test = currentTest(result);
        test.log(Status.FAIL, result.getThrowable());

        try {
            String path = ScreenshotUtil.capture(DriverFactory.getDriver(), result.getMethod().getMethodName());
            if (path != null) {
                test.addScreenCaptureFromPath(path);
            }
        } catch (Exception e) {
            test.log(Status.WARNING, "Could not attach screenshot: " + e.getMessage());
        }
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        Throwable reason = result.getThrowable();
        currentTest(result).log(Status.SKIP, reason == null ? "Test skipped" : "Test skipped: " + reason.getMessage());
    }

    @Override
    public void onFinish(ITestContext context) {
        getExtent().flush();
    }
}