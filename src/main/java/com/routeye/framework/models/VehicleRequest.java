
package com.routeye.framework.models;

public class VehicleRequest {
	private String vehicleBrandName;
    private String vehicleModelName;
    private String compactionType;
    private String assetType;
    private String vehicleType;

    public String getvehicleBrandName() {
        return vehicleBrandName;
    }

    public VehicleRequest setVehicleBrandName(String vehicleBrandName) {
        this.vehicleBrandName = vehicleBrandName;
        return this;
    }

    public String getVehicleModelName() {
        return vehicleModelName;
    }

    public VehicleRequest setVehicleModelName(String vehicleModelName) {
        this.vehicleModelName = vehicleModelName;
        return this;
    }

    public String getCompactionType() {
        return compactionType;
    }

    public VehicleRequest setCompactionType(String compactionType) {
        this.compactionType = compactionType;
        return this;
    }

    public String getAssetType() {
        return assetType;
    }

    public VehicleRequest setAssetType(String assetType) {
        this.assetType = assetType;
        return this;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public VehicleRequest setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
        return this;
    }

	
}
