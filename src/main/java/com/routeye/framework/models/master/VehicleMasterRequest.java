package com.routeye.framework.models.master;

public class VehicleMasterRequest {
	private String vehicleNumber;
    private String chassisNumber;
    private String engineNumber;
    private String vehicleBrandName;
    private String vehicleModelName;
    private String assetType;
    private String assetName;



    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public VehicleMasterRequest setVehicleNumber(String vehicleNumber) {
        this.vehicleNumber = vehicleNumber;
        return this;
    }

    public String getChassisNumber() {
        return chassisNumber;
    }

    public VehicleMasterRequest setChassisNumber(String chassisNumber) {
        this.chassisNumber = chassisNumber;
        return this;
    }

    public String getEngineNumber() {
        return engineNumber;
    }

    public VehicleMasterRequest setEngineNumber(String engineNumber) {
        this.engineNumber = engineNumber;
        return this;
    }

    public String getVehicleBrandName() {
        return vehicleBrandName;
    }

    public VehicleMasterRequest setVehicleBrandName(String vehicleBrandName) {
        this.vehicleBrandName = vehicleBrandName;
        return this;
    }

    public String getVehicleModelName() {
        return vehicleModelName;
    }

    public VehicleMasterRequest setVehicleModelName(String vehicleModelName) {
        this.vehicleModelName = vehicleModelName;
        return this;
    }
    
    public String getAssetType() {
        return assetType;
    }

    public VehicleMasterRequest setAssetType(String assetType) {
        this.assetType = assetType;
        return this;
    }
    
    public String getAssetName() {
        return assetName;
    }

    public VehicleMasterRequest setAssetName(String assetName) {
        this.assetName = assetName;
        return this;
    }
    

}

