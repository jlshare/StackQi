package com.jlshare.auth.session.service;

import com.jlshare.auth.infra.token.bean.DeviceType;
import com.jlshare.auth.session.bean.SessionBean;

public interface LoginSessionService {


    /**
     * 声明自己是哪种登录策略
     * @return 策略名称
     */
    String getLoginPolicy();

    String getSimpleLoginPolicyName();


    /**
     * 创建登录会话。设备 ID 用于识别重复登录，设备名称用于展示，两者均可为空。
     */
    SessionBean createLoginSession(Long userId, DeviceType deviceType, String deviceId, String deviceName);

    /**
     * 移除某次会话，在主动退出时使用
     */
    void removeOneSession();

    /**
     * 更新一次会话，会话的id不变，但是内部的细节发生变成
     * 使用在刷新令牌 和 换access_token 时使用
     */
    void updateOneSession();

    /**
     * 核对已验签的访问令牌。userId、sid、accessId 分别来自 sub、sid、jti。
     * 校验成功正常返回，会话失效时抛出认证异常。
     */
    void validateOneSession(Long userId, String sid, String accessId);
}
