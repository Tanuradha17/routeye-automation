package com.routeye.framework.models;

/** Input data for one geo-location (geofence) created via Geo-Location -> Create Geo-Location. */
public class GeoLocationRequest {

    private String shape = "Circle";   // Circle | Rectangle | Polygon
    private String name;
    private String phone;
    private int colorIndex = 0;        // 0 = first swatch ... 5 = last swatch
    private String referenceId;
    private String tag;                // optional
    private String state;              // required
    private String latitude;           // required
    private String longitude;          // required
    private String radiusMeters;       // required for Circle

    public String getShape() { return shape; }
    public GeoLocationRequest setShape(String shape) { this.shape = shape; return this; }

    public String getName() { return name; }
    public GeoLocationRequest setName(String name) { this.name = name; return this; }

    public String getPhone() { return phone; }
    public GeoLocationRequest setPhone(String phone) { this.phone = phone; return this; }

    public int getColorIndex() { return colorIndex; }
    public GeoLocationRequest setColorIndex(int colorIndex) { this.colorIndex = colorIndex; return this; }

    public String getReferenceId() { return referenceId; }
    public GeoLocationRequest setReferenceId(String referenceId) { this.referenceId = referenceId; return this; }

    public String getTag() { return tag; }
    public GeoLocationRequest setTag(String tag) { this.tag = tag; return this; }

    public String getState() { return state; }
    public GeoLocationRequest setState(String state) { this.state = state; return this; }

    public String getLatitude() { return latitude; }
    public GeoLocationRequest setLatitude(String latitude) { this.latitude = latitude; return this; }

    public String getLongitude() { return longitude; }
    public GeoLocationRequest setLongitude(String longitude) { this.longitude = longitude; return this; }

    public String getRadiusMeters() { return radiusMeters; }
    public GeoLocationRequest setRadiusMeters(String radiusMeters) { this.radiusMeters = radiusMeters; return this; }
}

