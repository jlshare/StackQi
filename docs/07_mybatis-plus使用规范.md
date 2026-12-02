

一、配置注意事项
1、关于时间
必须显示标明系统时区，spring.datasource.hikari.data-source-properties.connectionTimeZone="Asia/Shanghai"

2、关于字段映射
主键id使用 @TableId 来表名主键，以及生成方式
@TableId(value = "role_id", type = IdType.ASSIGN_ID)
如果需要自定义主键的生成方式,实现 IdentifierGenerator 并注册成 Spring Bean

普通字段使用
@TableField("del_flag") 来显示映射列明与字段，如果不显示标明，会根据配置中的驼峰自动映射

3、配置逻辑软删除
本应用在配置文件中配置了，  
global-config:
    db-config:
        logic-delete-field: delFlag
        logic-delete-value: 2
        logic-not-delete-value: 0
建议保持全应用统一，如需额外逻辑删除，可以使用@TableLogic 来标明，优先级高于配置文件。
