package com.jlshare.auth.session.bean;

public class SessionManageBean {

    private String accessId;

    private String refreshId;

    public SessionManageBean(String accessId, String refreshId) {
        this.accessId = accessId;
        this.refreshId = refreshId;
    }

    public String getAccessId() {
        return accessId;
    }

    public void setAccessId(String accessId) {
        this.accessId = accessId;
    }

    public String getRefreshId() {
        return refreshId;
    }

    public void setRefreshId(String refreshId) {
        this.refreshId = refreshId;
    }

    @Override
    public String toString() {
        return "SessionManageBean{" +
                "accessId='" + accessId + '\'' +
                ", refreshId='" + refreshId + '\'' +
                '}';
    }
}
