# j-auth 配置项说明

`j-auth` 使用 `application.yaml` 配置 HTTP 服务并加载 `auth.yaml`。`auth.jwt` 管理访问令牌和刷新令牌的签发与校验，`auth.session` 配置登录会话策略。 [application.yaml](../j-auth/src/main/resources/application.yaml) · [auth.yaml](../j-auth/src/main/resources/auth.yaml)

## `application.yaml`

| 配置项 | 当前值 | 作用 |
| --- | --- | --- |
| `server.port` | `8080` | HTTP 服务的监听端口。本地启动后可通过 `localhost:8080` 访问服务。 |
| `spring.config.import` | `classpath:auth.yaml` | 启动时从运行时类路径根目录加载 `auth.yaml`。这是必需的导入项，文件缺失会导致配置加载失败。 |

加载、注册和绑定的过程见 [第 02 篇 Spring Boot 配置说明](02_spring_boot_configuration.md)。

## `auth.yaml` 中的 JWT 配置

| 配置项 | 当前值 | 作用 |
| --- | --- | --- |
| `auth.jwt.issuer` | `com.jlshare` | 签发者标识。签发时写入 JWT 的 `iss`，接收方用同一个约定值检查令牌是谁签发的。 |
| `auth.jwt.audience` | `jlpro-api` | 接收者标识。签发时写入 JWT 的 `aud`，接收令牌的 API 检查其中是否包含自己约定的标识。 |
| `auth.jwt.access-token-ttl` | `15m` | Access Token 从签发起有效 15 分钟。签发时用它计算 `exp`，配置值至少为 1 秒。JWT 时间戳按秒写入。 |
| `auth.jwt.refresh-token-ttl` | `7d` | Refresh Token 从签发起有效 7 天。配置值至少为 1 秒。 |
| `auth.jwt.secret-base64` | `${AUTH_JWT_SECRET_BASE64:}` | 使用 Base64 文本保存 HS256 的签名密钥，由同一把密钥完成签发与验签。配置值来自环境变量。 |
| `auth.jwt.clock-skew` | `0s` | 校验 JWT 时间时允许的时钟容差。当前值为零。在多台机器之间设置正数时，校验会对过期时间 `exp` 和生效时间 `nbf`（如有）留出对应的容差。 |

`15m`、`0s`、`7d` 和 `30d` 会绑定为 Java 的 `Duration`。`m`、`s` 和 `d` 分别表示分钟、秒和天。 [Spring Boot 时长配置文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.typesafe-configuration-properties.conversion.durations) · [JWT 声明规范](https://www.rfc-editor.org/rfc/rfc7519.html#section-4.1) · [JJWT 时钟容差 API](https://raw.githubusercontent.com/jwtk/jjwt/0.12.6/api/src/main/java/io/jsonwebtoken/JwtParserBuilder.java)

### 密钥如何进入应用

先用安全随机数生成至少 32 字节的 HS256 密钥，再把这段字节做 Base64 编码，将得到的文本设置为 `AUTH_JWT_SECRET_BASE64`。Spring 从环境变量取值，`AuthConfig` 在启动时检查 Base64 格式和解码后的长度，再用创建好的密钥初始化签发服务和验签器。 [JJWT 密钥生成和编码说明](https://raw.githubusercontent.com/jwtk/jjwt/0.12.6/README.adoc)

占位符末尾的 `:` 表示环境变量缺失时使用空字符串，随后启动校验会报错。Base64 文本可还原出完整密钥，部署时应作为敏感配置保存。 [Spring Boot 配置占位符文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.files.property-placeholders) · [AuthConfig.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/AuthConfig.java)

## 签发和校验

单独签发或校验令牌时，业务模块只需注入 `JwtService`。登录时，会话服务生成一个 `sessionId`，为两枚令牌分别生成独立的 `tokenId`。同一次登录的访问令牌和刷新令牌共用 `subject`、`sessionId` 和 `deviceType`。续签时沿用当前会话的 ID 和设备类型，重新登录时生成新的会话 ID。

| 用途 | 签发 | 校验 | `token_type` |
| --- | --- | --- | --- |
| 访问业务接口 | `issueAccessToken(subject, accessTokenId, sessionId, deviceType)` | `verifyAccessToken(token)` | `access` |
| 刷新会话 | `issueRefreshToken(subject, refreshTokenId, sessionId, deviceType)` | `verifyRefreshToken(token)` | `refresh` |

`SingleSessionPolicy` 通过构造器注入与 `JwtServiceImpl` 共用的 `JwtTokenConfig`。创建会话时，服务端只读取一次当前时间，将同一个 `issuedAt` 作为第五个参数传给两个签发方法。双方都按配置中的有效期从整秒计算到期时间，因此登录响应和 Redis 字段过期时间可以直接使用计算结果，无需再解析刚签发的令牌。客户端传回的令牌仍须验签。

验签后从 `TokenContext` 读取用户 ID（`getSubject()`）、会话 ID（`getSessionId()`）、设备类型（`getDeviceType()`）和当前令牌 ID（`getTokenId()`）。两种令牌都要求 `sid` 为非空白字符串，`device_type` 为 `PC` 或 `MOBILE`。设备类型用于选择会话分组，同类型的不同登录由 `sid` 区分。

两种令牌共用 `AuthConfig` 装配的签名密钥和验签器。`token_type` 为必填声明。验签通过后，如果用途缺失、未知或与校验入口不匹配，服务会抛出 `UnsupportedJwtException`。 [AuthConfig.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/AuthConfig.java) · [JwtServiceImpl.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/service/impl/JwtServiceImpl.java)

`auth.session.max-session-lifetime` 配置为 `30d`，从首次登录开始计算。单会话策略在登录和续签时，取刷新令牌到期时间与会话上限中较早的一个，设置 Redis 字段的到期时间。接近上限时，即使 JWT 本身尚未过期，Redis 会话也可能已失效。

续签时由上层验签旧刷新令牌，为同一个 `sid` 签发两枚新令牌，再调用 `updateOneSession(userId, sid, oldRefreshId, newRefreshId, newAccessId, newRefreshExpiresAt)`。最后一项是新刷新令牌的 Unix 毫秒到期时间。会话策略核对旧 `refreshId`，在同一次 Redis 事务中替换两个 ID 并更新过期时间。只有提交成功才能把两枚新令牌返回客户端。
