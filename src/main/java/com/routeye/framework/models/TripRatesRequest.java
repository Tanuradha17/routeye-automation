package com.routeye.framework.models;

public class TripRatesRequest {
	private String tripRateName;
    private String rateLogic;
    private String rateUnitPrice;
    private String currencyType;
    private String taxIncluded;
    private String taxBillingType;
    
    
    public String getTripRateName() {
        return tripRateName;
    }

    public TripRatesRequest setTripRateName(String tripRateName) {
        this.tripRateName = tripRateName;
        return this;
    }

    public String getRateLogic() {
        return rateLogic;
    }

    public TripRatesRequest setRateLogic(String rateLogic) {
        this.rateLogic = rateLogic;
        return this;
    }

    public String getRateUnitPrice() {
        return rateUnitPrice;
    }

    public TripRatesRequest setRateUnitPrice(String rateUnitPrice) {
        this.rateUnitPrice = rateUnitPrice;
        return this;
    }

    public String getCurrencyType() {
        return currencyType;
    }

    public TripRatesRequest setCurrencyType(String currencyType) {
        this.currencyType = currencyType;
        return this;
    }

    public String getTaxIncluded() {
        return taxIncluded;
    }

    public TripRatesRequest setTaxIncluded(String taxIncluded) {
        this.taxIncluded = taxIncluded;
        return this;
    }
    
    public String getTaxBillingType() {
        return taxBillingType;
    }

    public TripRatesRequest setTaxBillingType(String taxBillingType) {
        this.taxBillingType = taxBillingType;
        return this;
    }

}
