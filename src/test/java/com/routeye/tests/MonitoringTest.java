package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.pages.monitoring.MonitoringPage;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

import java.util.List;

/**
 * Monitoring: the status chips, the asset list's pagination, and search.
 *
 * The numbers on this page are LIVE, so nothing is compared with a fixed
 * value - the chips are compared with each other and with the list total.
 * Uses SoftAssert so every check runs and all failures are reported together.
 */
public class MonitoringTest extends BaseTest {

    private static final int PAGE_SIZE = 10;

    @Test(description = "Monitoring: chips add up and filter the list; pagination and search work")
    public void statusChipsPaginationAndSearch() {
        ensureLoggedIn();

        MonitoringPage monitoring = new MonitoringPage(driver).open();
        SoftAssert soft = new SoftAssert();

        // 1. The chips add up, and the list total matches the All Devices chip
        Integer all = monitoring.chipCount(MonitoringPage.ALL_DEVICES);
        Integer online = monitoring.chipCount(MonitoringPage.ONLINE);
        Integer offline = monitoring.chipCount(MonitoringPage.OFFLINE);
        Assert.assertNotNull(all, "The All Devices chip should show a count");
        Assert.assertNotNull(online, "The Online chip should show a count");
        Assert.assertNotNull(offline, "The Offline chip should show a count");
        System.out.printf("[monitoring] All Devices=%d, Online=%d, Offline=%d%n", all, online, offline);

        soft.assertEquals(online + offline, (int) all, "Online + Offline should equal All Devices");
        soft.assertEquals(monitoring.listTotal(), (int) all,
                "The total in the list's page text should equal the All Devices chip");

        // 2. Click the chips left to right, as they appear on the page (after All Devices):
        //    Online, Offline, Motion, Halt, Idle, Seal, Unseal.
        //    Chips that show a number must filter the list down to that many assets;
        //    Motion and Idle show no number, so they only need to become selected.
        String[] chipsInOrder = {MonitoringPage.ONLINE, MonitoringPage.OFFLINE, MonitoringPage.MOTION,
                MonitoringPage.HALT, MonitoringPage.IDLE, MonitoringPage.SEAL, MonitoringPage.UNSEAL};
        for (String chip : chipsInOrder) {
            soft.assertTrue(monitoring.selectChip(chip), chip + " chip should become selected");
            if (chip.equals(MonitoringPage.MOTION) || chip.equals(MonitoringPage.IDLE)) {
                continue;
            }
            Integer count = monitoring.chipCount(chip);
            soft.assertNotNull(count, chip + " chip should show a count");
            if (count != null) {
                soft.assertTrue(monitoring.waitUntilListTotalIs(count),
                        "After clicking " + chip + " the list total should be " + count
                                + " but is " + monitoring.listTotal());
            }
        }

        soft.assertTrue(monitoring.selectChip(MonitoringPage.ALL_DEVICES), "All Devices chip should become selected");
        soft.assertTrue(monitoring.waitUntilListTotalIs(all),
                "Going back to All Devices should show all " + all + " assets again");

        // 3. Pagination
        List<String> firstPage = monitoring.cardImeis();
        Assert.assertTrue(firstPage.size() >= 2, "The list should show at least 2 assets, but shows " + firstPage.size());

        soft.assertFalse(monitoring.isPreviousPageEnabled(), "Previous page should be disabled on page 1");
        if (all > PAGE_SIZE) {
            monitoring.goToNextPage();
            soft.assertTrue(monitoring.waitUntilPageStartsAt(PAGE_SIZE + 1),
                    "Page 2 should start at row " + (PAGE_SIZE + 1));
            int[] summary = monitoring.paginationSummary();
            if (summary != null) {
                soft.assertEquals(summary[1], Math.min(2 * PAGE_SIZE, all), "Page 2 should end at the right row");
            }
            List<String> secondPage = monitoring.cardImeis();
            soft.assertFalse(secondPage.isEmpty(), "Page 2 should show assets");
            soft.assertNotEquals(secondPage.isEmpty() ? "" : secondPage.get(0), firstPage.get(0),
                    "Page 2 should start with a different asset than page 1");

            monitoring.goToPreviousPage();
            soft.assertTrue(monitoring.waitUntilPageStartsAt(1), "Going back should return to row 1");
        }

        // 4. Search with an asset that exists, then clear it
        String wanted = firstPage.get(0);
        String other = firstPage.get(1);
        monitoring.search(wanted);
        soft.assertTrue(monitoring.waitUntilCardsContain(wanted), "Searching " + wanted + " should show that asset");
        soft.assertTrue(monitoring.waitUntilCardsExclude(other), "Searching " + wanted + " should hide asset " + other);

        monitoring.search("");
        soft.assertTrue(monitoring.waitUntilListTotalIs(all),
                "Clearing the search should bring back all " + all + " assets");

        soft.assertAll();
    }
}
