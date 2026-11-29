/**
 * JWT Access Token 的签发与校验。
 *
 * <p>{@link com.jlshare.auth.infra.token.service.JwtService} 是令牌服务的入口。验签通过后返回
 * {@link com.jlshare.auth.infra.token.bean.TokenContext}，供调用方读取用户标识和令牌的时间信息。</p>
 *
 * <p>{@code config} 子包负责绑定 JWT 配置，并装配签名密钥、验签器和令牌服务。</p>
 */
package com.jlshare.auth.infra.token;
