# JLPro 项目结构

- `.agents/` 存放项目级 AI 技能。
- `docs/` 存放项目文档。
- `AGENTS.md` 说明项目结构及各项用途。
- `README.md` 介绍项目和使用方法。
- `pom.xml` 配置 Maven 构建和依赖。



关于依赖管理

父pom提供依赖版本管理，不引入依赖，子模块显示按需引入，减少依赖不透明和冗余声明。
<dependencyManagement> 此标签只是管理版本，非真实引入依赖。

子pom(子模块)需要引入HTTP服务，需要单独引入 ‘spring-boot-web'
子模块需要 Redis 时，在子 POM 中显式引入 `spring-boot-starter-data-redis`。
