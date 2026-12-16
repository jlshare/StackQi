package com.jlshare.auth.session.service;

import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.session.bean.SessionBean;

public interface LoginSessionService {

    /** 配置中的登录策略名称。 */
    String getLoginPolicy();

    /** 登录策略简称，单会话策略使用该简称作为 Redis Hash 字段名。 */
    String getSimpleLoginPolicyName();

    /**
     * 创建登录会话。设备 ID 用于识别重复登录，设备名称用于展示，两者均可为空。
     */
    SessionBean createLoginSession(Long userId, DeviceType deviceType, String deviceId, String deviceName);

    /**
     * 核对已验签的访问令牌。userId、sid、accessId 分别来自 sub、sid、jti。
     * 校验成功正常返回，会话失效时抛出认证异常。
     */
    void validateOneSession(Long userId, String sid, String accessId);

    /**
     * 上层已验签旧刷新令牌，并为同一 sid 签发了两枚新令牌。
     * 用旧刷新令牌的 jti 核对当前会话，成功后才可向客户端返回新令牌。
     * newRefreshExpiresAt 是新刷新令牌的 Unix 毫秒到期时间。
     */
    void updateOneSession(Long userId, String sid, String oldRefreshId,
                          String newRefreshId, String newAccessId, long newRefreshExpiresAt);

    /**
     * 主动退出，userId 和 sid 来自已认证的会话。
     * 目标会话已不存在时正常返回，不影响同一用户后续建立的新会话。
     */
    void removeOneSession(Long userId, String sid);
}
