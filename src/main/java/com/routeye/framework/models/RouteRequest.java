package com.routeye.framework.models;

import java.util.ArrayList;
import java.util.List;

/** Input data for one route created via Routes -> Create Route. */
public class RouteRequest {

    private boolean loopRoute;
    private String originSearchTerm;
    private String originMatchText;
    private final List<String[]> stoppages = new ArrayList<>();   // {searchTerm, matchText}
    private String destinationSearchTerm;
    private String destinationMatchText;
    private String travelMode = "Driving";
    private String routeName;
    private String referenceId;

    public boolean isLoopRoute() { return loopRoute; }
    public RouteRequest setLoopRoute(boolean loopRoute) { this.loopRoute = loopRoute; return this; }

    public String getOriginSearchTerm() { return originSearchTerm; }
    public RouteRequest setOriginSearchTerm(String v) { this.originSearchTerm = v; return this; }

    public String getOriginMatchText() { return originMatchText; }
    public RouteRequest setOriginMatchText(String v) { this.originMatchText = v; return this; }

    public List<String[]> getStoppages() { return stoppages; }
    public RouteRequest addStoppage(String searchTerm, String matchText) {
        this.stoppages.add(new String[]{searchTerm, matchText});
        return this;
    }

    public String getDestinationSearchTerm() { return destinationSearchTerm; }
    public RouteRequest setDestinationSearchTerm(String v) { this.destinationSearchTerm = v; return this; }

    public String getDestinationMatchText() { return destinationMatchText; }
    public RouteRequest setDestinationMatchText(String v) { this.destinationMatchText = v; return this; }

    public String getTravelMode() { return travelMode; }
    public RouteRequest setTravelMode(String travelMode) { this.travelMode = travelMode; return this; }

    public String getRouteName() { return routeName; }
    public RouteRequest setRouteName(String routeName) { this.routeName = routeName; return this; }

    public String getReferenceId() { return referenceId; }
    public RouteRequest setReferenceId(String referenceId) { this.referenceId = referenceId; return this; }
}

