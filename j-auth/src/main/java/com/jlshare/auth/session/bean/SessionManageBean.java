package com.jlshare.auth.session.bean;

import com.jlshare.auth.infra.token.bean.DeviceType;

/** Redis 中一次登录的会话详情。时间统一使用 Unix 毫秒时间戳。 */
public class SessionManageBean {

    /** 两枚令牌共用的 sid，续签时沿用。 */
    private String sessionId;

    /** 当前访问令牌的 jti。 */
    private String accessId;

    /** 当前刷新令牌的 jti。 */
    private String refreshId;

    /** 与 JWT 中的 device_type 一致。 */
    private DeviceType deviceType;

    /** 客户端提供的设备标识，用于识别同一设备的重复登录。 */
    private String deviceId;

    /** 在登录设备列表中展示的名称。 */
    private String deviceName;

    /** 本次会话的首次登录时间，续签时保留。 */
    private long loginTime;

    /** 最近一次成功续签的时间，尚未续签时为 null。 */
    private Long lastRefreshTime;

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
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

    public DeviceType getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(DeviceType deviceType) {
        this.deviceType = deviceType;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }

    public long getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(long loginTime) {
        this.loginTime = loginTime;
    }

    public Long getLastRefreshTime() {
        return lastRefreshTime;
    }

    public void setLastRefreshTime(Long lastRefreshTime) {
        this.lastRefreshTime = lastRefreshTime;
    }
}
