package com.routeye.framework.models.master;


public class GroupsRequest {
	private String groupType;
    private String contactNo;
    private String remark;
    


    public String getGroupType() {
        return groupType;
    }

    public GroupsRequest setGroupType(String groupType) {
        this.groupType = groupType;
        return this;
    }

    public String getContactNo() {
        return contactNo;
    }

    public GroupsRequest setContactNo(String contactNo) {
        this.contactNo = contactNo;
        return this;
    }

    public String getRemark() {
        return remark;
    }

    public GroupsRequest setRremark(String remark) {
        this.remark = remark;
        return this;
    }

   
    

}
