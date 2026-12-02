package com.jlshare.auth.rbac.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 
 * </p>
 *
 * @author jlshare
 * @since 2026-12-02
 */
@TableName("sys_permission")
@Schema(description = "权限")
public class SysPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "权限 ID，使用雪花算法")
    @TableId(value = "perm_id", type = IdType.ASSIGN_ID)
    private Long permId;

    @Schema(description = "权限名称")
    @TableField("perm_name")
    private String permName;

    @Schema(description = "权限标识")
    @TableField("perm_key")
    private String permKey;

    @Schema(description = "创建时间，由数据库生成")
    @TableField(value = "create_at", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createAt;

    @Schema(description = "更新时间，由数据库维护")
    @TableField(value = "update_at", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateAt;

    @Schema(description = "创建人")
    @TableField("create_by")
    private String createBy;

    @Schema(description = "更新人")
    @TableField("update_by")
    private String updateBy;

    @Schema(description = "删除标志，0 正常，2 已删除")
    @TableField("del_flag")
    private Integer delFlag;

    public Long getPermId() {
        return permId;
    }

    public void setPermId(Long permId) {
        this.permId = permId;
    }
    public String getPermName() {
        return permName;
    }

    public void setPermName(String permName) {
        this.permName = permName;
    }
    public String getPermKey() {
        return permKey;
    }

    public void setPermKey(String permKey) {
        this.permKey = permKey;
    }
    public LocalDateTime getCreateAt() {
        return createAt;
    }

    public void setCreateAt(LocalDateTime createAt) {
        this.createAt = createAt;
    }
    public LocalDateTime getUpdateAt() {
        return updateAt;
    }

    public void setUpdateAt(LocalDateTime updateAt) {
        this.updateAt = updateAt;
    }
    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }
    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }
    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }

    @Override
    public String toString() {
        return "SysPermission{" +
            "permId=" + permId +
            ", permName=" + permName +
            ", permKey=" + permKey +
            ", createAt=" + createAt +
            ", updateAt=" + updateAt +
            ", createBy=" + createBy +
            ", updateBy=" + updateBy +
            ", delFlag=" + delFlag +
        "}";
    }
}
