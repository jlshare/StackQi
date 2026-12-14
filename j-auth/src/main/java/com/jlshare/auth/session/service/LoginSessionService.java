package com.jlshare.auth.session.service;

import com.jlshare.auth.session.bean.SessionBean;

public interface LoginSessionService {


    /**
     * 声明自己是哪种登录策略
     * @return 策略名称
     */
    String getLoginPolicy();

    String getSimpleLoginPolicyName();


    /**
     * 为成功登录的会话创建会话并进行管理
     */
    SessionBean createLoginSession(Long userId);

    /**
     * 移除某次会话
     */
    void removeOneSession();

    /**
     * 更新一次会话，会话的id不变，但是内部的细节发生变成
     */
    void updateOneSession();

    void validateOneSession();







}
