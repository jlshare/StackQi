# Spring Boot 配置加载、Bean 注册与初始化

以 JLPro 的 `j-auth` 模块为例，Spring Boot 先加载配置，再通过组件扫描登记 `JwtTokenConfig2`，创建对象后绑定配置，最后调用 `@PostConstruct` 方法。项目使用 Spring Boot `3.5.9`。

## 配置文件如何加载

`JlShareApplication` 调用 `SpringApplication.run(...)` 启动应用。Spring Boot 在准备 `Environment` 时会查找默认的 `application` 配置文件。`j-auth/src/main/resources` 下的文件会进入运行时类路径，因此应用能读取这里的 `application.yaml`。 [Spring Boot 外部配置与默认搜索位置](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.files)

当前 `application.yaml` 通过 `spring.config.import` 声明 JWT 配置文件。

```yaml
server:
  port: 8080

spring:
  config:
    import: "classpath:auth.yaml"
```

`classpath:auth.yaml` 指向类路径根目录里的 `auth.yaml`。导入后，两份文件的属性都可以从同一个 `Environment` 读取。两份文件出现同一个键时，这里由被导入的 `auth.yaml` 优先。这个导入项没有 `optional:` 前缀，找不到 `auth.yaml` 时启动会失败。 [项目的 application.yaml](../j-auth/src/main/resources/application.yaml) · [Spring Boot 配置导入文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.files.importing)

`Environment` 还包含环境变量和命令行参数等属性源。例如，`auth.yaml` 中的 `${AUTH_JWT_SECRET_BASE64:}` 从环境变量取值，变量缺失时使用空字符串。命令行参数 `--auth.jwt.access-token-ttl=20m` 则可以覆盖 YAML 中的 `15m`。可以在 `auth.yaml` 中同时组织 `auth.jwt` 和 `auth.refresh-token`，Java 侧按各自的前缀绑定。 [项目的 auth.yaml](../j-auth/src/main/resources/auth.yaml) · [Spring Boot 属性源与覆盖顺序](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html) · [Spring Boot 属性占位符文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.files.property-placeholders)

## `@Component` 与组件扫描

`@Component` 标记一个可由 Spring 组件扫描发现的类。扫描命中后，容器登记它的 Bean 定义。创建 Bean 时，容器负责实例化、依赖注入和生命周期回调，其他 Spring Bean 可以通过构造器注入该对象。 [Spring Framework 组件扫描文档](https://docs.spring.io/spring-framework/reference/6.2/core/beans/classpath-scanning.html)

`@SpringBootApplication` 包含 `@ComponentScan`。默认从启动类所在的包及其子包扫描。JLPro 的启动类在 `com.jlshare.auth`，所以能扫描到 `com.jlshare.auth.infra.token.config.JwtTokenConfig` 上的 `@Component`。如果组件在默认扫描范围之外，可以通过 `@SpringBootApplication(scanBasePackages = ...)` 指定组件扫描范围。 [项目的启动类](../j-auth/src/main/java/com/jlshare/auth/JlShareApplication.java) · [Spring Boot 启动注解文档](https://docs.spring.io/spring-boot/3.5/reference/using/using-the-springbootapplication-annotation.html)

## `@ConfigurationProperties` 与配置类注册

`@ConfigurationProperties` 将指定前缀下的属性绑定到 Java 对象。项目里的 `@ConfigurationProperties(prefix = "auth")` 会用 `getJwt()` 和 `getRefreshToken()` 找到两个已初始化的嵌套对象，再向对应的 setter 赋值。`auth.jwt.access-token-ttl` 会映射到 `Jwt.accessTokenTtl`，其中 `15m` 会转换为 `Duration.ofMinutes(15)`。这种允许 YAML 的 `access-token-ttl` 对应 Java 的 `accessTokenTtl` 的命名转换，Spring Boot 称为宽松绑定。 [项目的 JwtTokenConfig](../j-auth/src/main/java/com/jlshare/auth/infra/token/config/JwtTokenConfig.java) · [Spring Boot 类型安全配置属性文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.typesafe-configuration-properties)

应用需要为配置类选择一种 Bean 注册方式。

| 注册方式 | 怎么用 | 适用场景 |
| --- | --- | --- |
| 组件扫描 | 配置类同时标注 `@Component` 和 `@ConfigurationProperties`。 | 当前 `JwtTokenConfig2` 的写法，使用 JavaBean 绑定。 |
| 显式注册 | 在启动类或其他 Spring 配置类上添加 `@EnableConfigurationProperties(JwtTokenConfig.class)`，属性类保留 `@ConfigurationProperties`。 | 希望在一个位置看到明确启用了哪些配置类。 |
| 配置属性扫描 | 在启动类上添加 `@ConfigurationPropertiesScan`，属性类保留 `@ConfigurationProperties`。 | 配置类较多，希望按包自动注册。默认扫描声明该注解的类所在包及其子包。 |

`@ConfigurationPropertiesScan` 会跳过已经标有 `@Component` 的类，这些类由普通组件扫描处理。若要把配置对象改成由 Spring Boot 通过构造器绑定的不可变对象，可以用显式注册或配置属性扫描。 [Spring Boot 配置类注册文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.typesafe-configuration-properties.enabling-annotated-types) · [Spring Boot 构造器绑定文档](https://docs.spring.io/spring-boot/3.5/reference/features/external-config.html#features.external-config.typesafe-configuration-properties.constructor-binding) · [配置属性扫描注解源码](https://raw.githubusercontent.com/spring-projects/spring-boot/v3.5.9/spring-boot-project/spring-boot/src/main/java/org/springframework/boot/context/properties/ConfigurationPropertiesScan.java)

## `@PostConstruct` 与初始化校验

Spring Boot 3 使用 `jakarta.annotation.PostConstruct`。普通 Bean 的回调写成无参数、返回 `void` 的实例方法。容器会在这个 Bean 的依赖注入和配置绑定完成后调用它。项目中的 `JwtTokenConfig.validate()` 用这个时机检查有效期和时钟容差。`AuthConfig` 在构造时单独校验 Base64 密钥。方法抛出异常时，该 Bean 初始化失败。 [Spring Framework 生命周期回调文档](https://docs.spring.io/spring-framework/reference/6.2/core/beans/annotation-config/postconstruct-and-predestroy-annotations.html) · [Jakarta Annotations 规范](https://jakarta.ee/specifications/annotations/2.1/annotations-spec-2.1.html)

下面把示例缩小到一个属性，演示三个注解如何配合。

```java
import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "auth.jwt")
public class JwtTtlExample {

    private Duration accessTokenTtl;

    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    public void setAccessTokenTtl(Duration accessTokenTtl) {
        this.accessTokenTtl = accessTokenTtl;
    }

    @PostConstruct
    void validate() {
        if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
            throw new IllegalStateException("auth.jwt.access-token-ttl must be positive");
        }
    }
}
```

## 三个注解一起用时的执行顺序

**加载配置 → 扫描并登记 Bean → 实例化和注入依赖 → 绑定配置属性 → 调用 `@PostConstruct` 方法。**

1. **加载配置。** Spring Boot 读取 `application.yaml` 及其导入的 `auth.yaml`，准备 `Environment`。
2. **登记 Bean。** 组件扫描发现类上的 `@Component`，把这个类的 Bean 定义登记到容器中。
3. **创建实例。** Spring 调用构造器并处理依赖注入。在当前的 JavaBean 绑定方式下，构造器执行时配置属性还未绑定。
4. **绑定属性。** Spring Boot 的 `ConfigurationPropertiesBindingPostProcessor` 在初始化前，根据 `@ConfigurationProperties` 的前缀读取、转换并绑定属性。
5. **调用初始化方法。** Spring Framework 的 `CommonAnnotationBeanPostProcessor` 处理 `@PostConstruct`。此时 `validate()` 可以读取绑定后的值。 [Spring Boot 配置绑定处理器源码](https://raw.githubusercontent.com/spring-projects/spring-boot/v3.5.9/spring-boot-project/spring-boot/src/main/java/org/springframework/boot/context/properties/ConfigurationPropertiesBindingPostProcessor.java) · [Spring Framework 通用注解处理器源码](https://raw.githubusercontent.com/spring-projects/spring-framework/v6.2.15/spring-context/src/main/java/org/springframework/context/annotation/CommonAnnotationBeanPostProcessor.java) · [Spring Framework 初始化回调源码](https://raw.githubusercontent.com/spring-projects/spring-framework/v6.2.15/spring-beans/src/main/java/org/springframework/beans/factory/annotation/InitDestroyAnnotationBeanPostProcessor.java)

这一顺序由容器生命周期和处理器的优先级决定。交换类上两行注解的位置，执行顺序也一样。如果把 `access-token-ttl` 写成无法转换为 `Duration` 的值，失败发生在绑定阶段。如果写成能绑定的 `0s`，则会进入 `@PostConstruct`，再由业务校验报错。
