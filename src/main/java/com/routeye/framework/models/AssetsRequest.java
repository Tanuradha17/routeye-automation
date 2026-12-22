package com.routeye.framework.models;

public class AssetsRequest {
	private String assetsName;
    private String assetsType;

    public String getAssetsName() {
        return assetsName;
    }

    public AssetsRequest setAssetsName(String assetsName) {
        this.assetsName = assetsName;
        return this;
    }

    public String getAssetsType() {
        return assetsType;
    }

    public AssetsRequest setAssetsType(String assetsType) {
        this.assetsType = assetsType;
        return this;
    }

}
