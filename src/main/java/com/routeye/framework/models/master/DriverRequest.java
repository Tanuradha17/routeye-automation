package com.routeye.framework.models.master;


public class DriverRequest {
	private String driverName;
    private String driverContactNo;
    private String driverEmail;
    private String driverLicenseNo;
    private String driverAadhaarNo;
    private String status;


    public String getDriverName() {
        return driverName;
    }

    public DriverRequest setDriverName(String driverName) {
        this.driverName = driverName;
        return this;
    }

    public String getDriverContactNo() {
        return driverContactNo;
    }

    public DriverRequest setDriverContactNo(String driverContactNo) {
        this.driverContactNo = driverContactNo;
        return this;
    }

    public String getDriverEmail() {
        return driverEmail;
    }

    public DriverRequest setDriverEmail(String driverEmail) {
        this.driverEmail = driverEmail;
        return this;
    }

    public String getDriverLicenseNo() {
        return driverLicenseNo;
    }

    public DriverRequest setDriverLicenseNo(String driverLicenseNo) {
        this.driverLicenseNo = driverLicenseNo;
        return this;
    }

    public String getDriverAadhaarNo() {
        return driverAadhaarNo;
    }

    public DriverRequest setDriverAadhaarNo(String driverAadhaarNo) {
        this.driverAadhaarNo = driverAadhaarNo;
        return this;
    }
    
    public String getStatus() {
        return status;
    }

    public DriverRequest setStatus(String status) {
        this.status = status;
        return this;
    }
    

}
