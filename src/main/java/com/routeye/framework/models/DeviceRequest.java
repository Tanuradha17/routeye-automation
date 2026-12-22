package com.routeye.framework.models;


public class DeviceRequest {
	private String deviceModelName;
    private String manufacturerName;
    private String deviceType;
    private String ipAddress;
    private String port;

    public String getDeviceModelName() {
        return deviceModelName;
    }

    public DeviceRequest setDeviceModelName(String deviceModelName) {
        this.deviceModelName = deviceModelName;
        return this;
    }

    public String getManufacturerName() {
        return manufacturerName;
    }

    public DeviceRequest setManufacturerName(String manufacturerName) {
        this.manufacturerName = manufacturerName;
        return this;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public DeviceRequest setDeviceType(String deviceType) {
        this.deviceType = deviceType;
        return this;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public DeviceRequest setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
        return this;
    }

    public String getPort() {
        return port;
    }

    public DeviceRequest setPort(String port) {
        this.port = port;
        return this;
    }

	
}








