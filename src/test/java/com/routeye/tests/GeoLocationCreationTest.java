package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.GeoLocationRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.geolocation.GeoLocationListPage;
import org.testng.Assert;
import org.testng.annotations.Test;

public class GeoLocationCreationTest extends BaseTest {

    @Test(description = "Log in and create a circle geo-location via Geo-Location -> Create Geo-Location")
    public void createCircleGeoLocation() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));

        GeoLocationListPage list = new NavigationBar(driver).goToGeoLocation();

        // Hyphen separator, same convention as ClientCreationTest
        String uniqueName = ConfigReader.get("geo.name") + "-" + System.currentTimeMillis();

        GeoLocationRequest request = new GeoLocationRequest()
                .setShape("Circle")
                .setName(uniqueName)
                .setPhone(ConfigReader.get("geo.phone"))
                .setColorIndex(Integer.parseInt(ConfigReader.get("geo.color.index")))
                .setReferenceId(ConfigReader.get("geo.reference.id"))
                .setState(ConfigReader.get("geo.state"))
                .setLatitude(ConfigReader.get("geo.latitude"))
                .setLongitude(ConfigReader.get("geo.longitude"))
                .setRadiusMeters(ConfigReader.get("geo.radius"));

        list.clickCreateGeoLocation().fillAndSubmit(request);

        Assert.assertTrue(list.isGeoLocationPresent(uniqueName),
                "Geo-location was not created: " + uniqueName);
    }
}
