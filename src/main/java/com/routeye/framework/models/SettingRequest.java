package com.routeye.framework.models;

public class SettingRequest {
	private String deviceModelName;
    private String manufacturerName;
    private String deviceType;
    private String ipAddress;
    private String port;

    public String getDeviceModelName() {
        return deviceModelName;
    }

    public SettingRequest setDeviceModelName(String deviceModelName) {
        this.deviceModelName = deviceModelName;
        return this;
    }

    public String getManufacturerName() {
        return manufacturerName;
    }

    public SettingRequest setManufacturerName(String manufacturerName) {
        this.manufacturerName = manufacturerName;
        return this;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public SettingRequest setDeviceType(String deviceType) {
        this.deviceType = deviceType;
        return this;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public SettingRequest setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
        return this;
    }

    public String getPort() {
        return port;
    }

    public SettingRequest setPort(String port) {
        this.port = port;
        return this;
    }

	

	
}
