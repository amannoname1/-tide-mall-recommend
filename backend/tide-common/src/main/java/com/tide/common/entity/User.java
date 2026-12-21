package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体
 */
@Data
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String nickname;

    private String avatar;

    private String phone;

    private Integer gender;

    /** 偏好风格标签，逗号分隔 */
    private String styleTags;

    /** 账户余额 */
    private java.math.BigDecimal balance;

    /** 0普通用户 1管理员 */
    private Integer role;

    /** 企业账号所属企业（role=3 时有效） */
    private Long enterpriseId;

    private LocalDateTime createdAt;

    /** 身高(cm)：用于尺码推荐 */
    private Integer height;

    /** 体重(kg)：用于尺码推荐 */
    private Integer weight;

    /** 体型：偏瘦/标准/偏壮 */
    private String bodyType;
}
