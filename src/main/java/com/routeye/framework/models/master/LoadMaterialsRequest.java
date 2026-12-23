package com.routeye.framework.models.master;


public class LoadMaterialsRequest {
	private String materialName;
    private String category;
    private String status;
    private String isExciseItem;
    private String isHazardous;
    private String remarks;


    public String getMaterialName() {
        return materialName;
    }

    public LoadMaterialsRequest setMaterialName(String materialName) {
        this.materialName = materialName;
        return this;
    }

    public String getCategory() {
        return category;
    }

    public LoadMaterialsRequest setCategory(String category) {
        this.category = category;
        return this;
    }

    public String getStatus() {
        return status;
    }

    public LoadMaterialsRequest setStatus(String status) {
        this.status = status;
        return this;
    }
    
    public String getIsExciseItem() {
        return isExciseItem;
    }

    public LoadMaterialsRequest setIsExciseItem(String isExciseItem) {
        this.isExciseItem = isExciseItem;
        return this;
    }
    
    public String getIsHazardous() {
        return isHazardous;
    }

    public LoadMaterialsRequest setIsHazardous(String isHazardous) {
        this.isHazardous = isHazardous;
        return this;
    }
    
    public String getRemarks() {
        return remarks;
    }

    public LoadMaterialsRequest setRemarks(String remarks) {
        this.remarks = remarks;
        return this;
    } 
    

}
