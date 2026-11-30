

1、代码位置
j-auth/src/main/java/com/jlshare/auth/infra/token

2、JWT 签发和验签逻辑

接口
j-auth/src/main/java/com/jlshare/auth/infra/token/service/JwtService.java

具体实现
j-auth/src/main/java/com/jlshare/auth/infra/token/service/impl/JwtServiceImpl.java

业务逻辑中只需要注入 JwtService.java 即可。

3、配置文件以及绑定

在配置文件 auth.yaml 中填写相关参数

在 JwtTokenConfig.java 中 通过 @ConfigurationProperties(prefix = "auth.jwt") 实现参数绑定
通过 @PostConstruct 实现对参数的校验，确保在应用实例化之前执行校验，此时该类未注入spring容器中。

4、核心配置类

AuthConfig.java 此类通过 @Configuration 标记为配置类，并被spring容器托管
通过 @EnableConfigurationProperties(JwtTokenConfig.class) 将配置文件类 注册为单例，并通过构造器注入

private final SecretKey jwtSigningKey

通过构造器完成密钥的注入和复用，密钥仅在此类中保存，并且赋值给需要密钥的服务，确保密钥的基本安全

此类完成，jwtParser 验签器 和 jwtService Jwt服务的注册，如果需要修改，可以重新实现  jwtService 并在此注入。


5、密钥的保底机制
第一层保底：
auth.yaml 中的 auth.jwt.secret-base64 会先尝试读取环境变量中的 AUTH_JWT_SECRET_BASE64 如果读取失败，会使用后面的默认密钥，
如果存在这个环境变量，哪怕是空值也不会使用默认密钥
第二次保底：
@Value("${auth.jwt.secret-base64:}") String secretBase64
注入适合先读取配置文件的值，如果没有可以走后面的冒号，增加保底机制。

