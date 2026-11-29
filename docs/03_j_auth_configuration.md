# j-auth 配置项说明

`j-auth` 使用 `application.yaml` 配置 HTTP 服务并加载 `auth.yaml`。`auth.yaml` 中的 `auth.jwt` 管理 Access Token 的签发和校验参数，`auth.refresh-token` 定义刷新会话的时限。 [application.yaml](../j-auth/src/main/resources/application.yaml) · [auth.yaml](../j-auth/src/main/resources/auth.yaml)

## `application.yaml`

| 配置项 | 当前值 | 作用 |
| --- | --- | --- |
| `server.port` | `8080` | HTTP 服务的监听端口。本地启动后可通过 `localhost:8080` 访问服务。 |
| `spring.config.import` | `classpath:auth.yaml` | 启动时从运行时类路径根目录加载 `auth.yaml`。这是必需的导入项，文件缺失会导致配置加载失败。 |

加载、注册和绑定的过程见 [第 02 篇 Spring Boot 配置说明](02_spring_boot_configuration.md)。

## `auth.yaml` 中的 Access Token 配置

| 配置项 | 当前值 | 作用 |
| --- | --- | --- |
| `auth.jwt.issuer` | `com.jlshare` | 签发者标识。签发时写入 JWT 的 `iss`，接收方用同一个约定值检查令牌是谁签发的。 |
| `auth.jwt.audience` | `jlpro-api` | 接收者标识。签发时写入 JWT 的 `aud`，接收令牌的 API 检查其中是否包含自己约定的标识。 |
| `auth.jwt.access-token-ttl` | `15m` | Access Token 从签发起有效 15 分钟。签发时用它计算 `exp`，配置值至少为 1 秒。JWT 时间戳按秒写入。 |
| `auth.jwt.secret-base64` | `${AUTH_JWT_SECRET_BASE64:}` | 使用 Base64 文本保存 HS256 的签名密钥，由同一把密钥完成签发与验签。配置值来自环境变量。 |
| `auth.jwt.clock-skew` | `0s` | 校验 JWT 时间时允许的时钟容差。当前值为零。在多台机器之间设置正数时，校验会对过期时间 `exp` 和生效时间 `nbf`（如有）留出对应的容差。 |

`15m`、`0s`、`7d` 和 `30d` 会绑定为 Java 的 `Duration`。`m`、`s` 和 `d` 分别表示分钟、秒和天。 [Spring Boot 时长配置文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.typesafe-configuration-properties.conversion.durations) · [JWT 声明规范](https://www.rfc-editor.org/rfc/rfc7519.html#section-4.1) · [JJWT 时钟容差 API](https://raw.githubusercontent.com/jwtk/jjwt/0.12.6/api/src/main/java/io/jsonwebtoken/JwtParserBuilder.java)

### 密钥如何进入应用

先用安全随机数生成至少 32 字节的 HS256 密钥，再把这段字节做 Base64 编码，将得到的文本设置为 `AUTH_JWT_SECRET_BASE64`。Spring 读取环境变量，`JwtTokenConfig` 在初始化时检查能否按 Base64 解码，以及解码后的长度是否达到 32 字节。签名和验签使用的是解码后的字节。 [JJWT 密钥生成和编码说明](https://raw.githubusercontent.com/jwtk/jjwt/0.12.6/README.adoc)

占位符末尾的 `:` 表示环境变量缺失时使用空字符串，随后启动校验会报错。Base64 文本可还原出完整密钥，部署时应作为敏感配置保存。 [Spring Boot 配置占位符文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.files.property-placeholders) · [JwtTokenConfig.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/JwtTokenConfig.java)

## `auth.yaml` 中的刷新会话配置

| 配置项 | 当前值 | 作用 |
| --- | --- | --- |
| `auth.refresh-token.idle-timeout` | `7d` | 刷新会话的空闲时限。首次登录或每次成功续签后重新计算。连续 7 天没有成功续签，就需要重新登录。 |
| `auth.refresh-token.max-session-lifetime` | `30d` | 刷新会话的最长存续时间。从首次登录开始计算。续签可以更新空闲截止时间，会话的最长截止时间仍以首次登录为起点。 |

续签时，新的 Refresh Token 到期时间取「本次续签时间 + `7d`」和「首次登录时间 + `30d`」中的较早值。例如，登录满 29 天时成功续签，新的 Refresh Token 最多还能用 1 天。

`AuthConfig` 注册 `JwtTokenConfig` 和单例签名密钥，`JwtServiceImpl2` 使用它们签发和验证 Access Token。`JwtTokenConfig2` 已绑定并校验刷新会话的两个时限，续签服务接入后执行这些规则。 [AuthConfig.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/AuthConfig.java) · [JwtTokenConfig2.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/JwtTokenConfig2.java) · [JwtServiceImpl.java](../j-auth/src/main/java/com/jlshare/auth/infra/token/service/impl/JwtServiceImpl.java)
