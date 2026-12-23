package com.routeye.framework.models.master;
	
	public class PartyRequest {
		private String partyName;
	    private String statusParty;
	    private String partyRole;
	    private String partyCode;
	    private String organizationType;
	    private String mobileNumber;
	    private String emailId;



	    public String getPartyName() {
	        return partyName;
	    }

	    public PartyRequest setPartyName(String partyName) {
	        this.partyName = partyName;
	        return this;
	    }

	    public String getStatusParty() {
	        return statusParty;
	    }

	    public PartyRequest setStatusParty(String statusParty) {
	        this.statusParty = statusParty;
	        return this;
	    }

	    public String getPartyRole() {
	        return partyRole;
	    }

	    public PartyRequest setPartyRole(String partyRole) {
	        this.partyRole = partyRole;
	        return this;
	    }
	    
	    public String getPartyCode() {
	        return partyCode;
	    }

	    public PartyRequest setPartyCode(String partyCode) {
	        this.partyCode = partyCode;
	        return this;
	    }
	    
	    public String getOrganizationType() {
	        return organizationType;
	    }

	    public PartyRequest setOrganizationType(String organizationType) {
	        this.organizationType = organizationType;
	        return this;
	    }
	    
	    public String getMobileNumber() {
	        return mobileNumber;
	    }

	    public PartyRequest setMobileNumber(String mobileNumber) {
	        this.mobileNumber = mobileNumber;
	        return this;
	    } 
	    
	    public String getEmailId() {
	        return emailId;
	    }

	    public PartyRequest setEmailId(String emailId) {
	        this.emailId = emailId;
	        return this;
	    } 
	    


}
