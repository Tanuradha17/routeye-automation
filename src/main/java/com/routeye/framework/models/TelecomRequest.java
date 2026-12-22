package com.routeye.framework.models;

public class TelecomRequest {
	private String telecomServiceProviderName;
    private String telecomOperatorName;

    public String getTelecomServiceProviderName() {
        return telecomServiceProviderName;
    }

    public TelecomRequest setTelecomServiceProviderName(String telecomServiceProviderName) {
        this.telecomServiceProviderName = telecomServiceProviderName;
        return this;
    }

    public String getTelecomOperatorName() {
        return telecomOperatorName;
    }

    public TelecomRequest setTelecomOperatorName(String telecomOperatorName) {
        this.telecomOperatorName = telecomOperatorName;
        return this;
    }


}
