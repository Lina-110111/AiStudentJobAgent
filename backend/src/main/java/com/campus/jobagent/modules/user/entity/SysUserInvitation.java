package com.campus.jobagent.modules.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.jobagent.common.entity.BaseEntity;

import java.time.LocalDateTime;

@TableName("sys_user_invitation")
public class SysUserInvitation extends BaseEntity {

    private Long userId;
    private String tokenHash;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private Long createdBy;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(LocalDateTime usedAt) {
        this.usedAt = usedAt;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }
}
