package com.routeye.framework.models.master;
	
	public class FieldOfficersRequest {
		private String officerName;
	    private String statusOfficer;
	    private String officerCode;
	    private String organizationType;
	    private String mobileNumber;
	    private String emailId;
	    private String designationType;
	    private String linkGeofence;


	    public String getOfficerName() {
	        return officerName;
	    }

	    public FieldOfficersRequest setOfficerName(String officerName) {
	        this.officerName = officerName;
	        return this;
	    }

	    public String getStatusOfficer() {
	        return statusOfficer;
	    }

	    public FieldOfficersRequest setStatusOfficer(String statusOfficer) {
	        this.statusOfficer = statusOfficer;
	        return this;
	    }

	    public String getOfficerCode() {
	        return officerCode;
	    }

	    public FieldOfficersRequest setOfficerCode(String officerCode) {
	        this.officerCode = officerCode;
	        return this;
	    }
	    
	    public String getOrganizationType() {
	        return organizationType;
	    }

	    public FieldOfficersRequest setOrganizationType(String organizationType) {
	        this.organizationType = organizationType;
	        return this;
	    }
	    
	    public String getMobileNumber() {
	        return mobileNumber;
	    }

	    public FieldOfficersRequest setMobileNumber(String mobileNumber) {
	        this.mobileNumber = mobileNumber;
	        return this;
	    } 
	    
	    
	    public String getEmailId() {
	        return emailId;
	    }

	    public FieldOfficersRequest setEmailId(String emailId) {
	        this.emailId = emailId;
	        return this;
	    } 
	    
	    public String getDesignationType() {
	        return designationType;
	    }

	    public FieldOfficersRequest setDesignationType(String designationType) {
	        this.designationType = designationType;
	        return this;
	    }
	    
	    public String getLinkGeofence() {
	        return linkGeofence;
	    }

	    public FieldOfficersRequest setLinkGeofence(String linkGeofence) {
	        this.linkGeofence = linkGeofence;
	        return this;
	    }



}
