package com.routeye.tests;

import com.routeye.framework.config.ConfigReader;
import com.routeye.framework.models.GeoLocationRequest;
import com.routeye.framework.models.RouteRequest;
import com.routeye.framework.pages.LoginPage;
import com.routeye.framework.pages.NavigationBar;
import com.routeye.framework.pages.geolocation.GeoLocationListPage;
import com.routeye.framework.pages.route.RouteListPage;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * Self-contained: creates its own origin and destination geo-locations first,
 * so it never depends on which geo-locations happen to exist on UAT.
 */
public class RouteCreationTest extends BaseTest {

    @Test(description = "Create two geo-locations, then a driving route between them")
    public void createRouteBetweenTwoGeoLocations() {
        new LoginPage(driver).loginUsingSavedSessionOrCredentials(
                ConfigReader.get("test.username"), ConfigReader.get("test.password"));

        String stamp = String.valueOf(System.currentTimeMillis());
        String originName = "RouteOrigin-" + stamp;
        String destinationName = "RouteDest-" + stamp;

        GeoLocationListPage geoList = new NavigationBar(driver).goToGeoLocation();

        geoList.clickCreateGeoLocation().fillAndSubmit(geo(originName,
                ConfigReader.get("route.origin.lat"), ConfigReader.get("route.origin.lng")));
        geoList.clickCreateGeoLocation().fillAndSubmit(geo(destinationName,
                ConfigReader.get("route.destination.lat"), ConfigReader.get("route.destination.lng")));

        RouteListPage routes = geoList.goToRoutesTab();

        String routeName = ConfigReader.get("route.name") + "-" + stamp;
        RouteRequest request = new RouteRequest()
                .setOriginSearchTerm(originName)
                .setOriginMatchText(originName)
                .setDestinationSearchTerm(destinationName)
                .setDestinationMatchText(destinationName)
                .setTravelMode(ConfigReader.get("route.travel.mode"))
                .setRouteName(routeName)
                .setReferenceId(ConfigReader.get("route.reference.id"));

        routes.clickCreateRoute().fillAndSubmit(request);

        Assert.assertTrue(routes.openRouteList().isRoutePresent(routeName),
                "Route was not created: " + routeName);
    }

    private GeoLocationRequest geo(String name, String lat, String lng) {
        return new GeoLocationRequest()
                .setShape("Circle")
                .setName(name)
                .setState(ConfigReader.get("geo.state"))
                .setLatitude(lat)
                .setLongitude(lng)
                .setRadiusMeters(ConfigReader.get("geo.radius"));
    }
}
