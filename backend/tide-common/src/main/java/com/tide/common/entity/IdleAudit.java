package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 个人闲置物品审核单。
 *
 * <p>完整链路：
 * <pre>
 *   个人卖家填写物品信息 → 提交给企业
 *        ↓  status = 0 待审核
 *   企业审核
 *        ├─ 通过 → status = 1，自动创建商品并上架（productId 记录生成的商品）
 *        └─ 驳回 → status = 2，填写驳回原因，物品退回给个人
 *        ↓
 *   个人可撤回 → status = 3
 * </pre>
 *
 * <p>提交时就地保存物品信息快照，这样即使商品被改动或删除，
 * 审核记录仍然完整可查。
 */
@Data
@TableName("t_idle_audit")
public class IdleAudit {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 提交人（个人卖家） */
    private Long userId;

    /** 受理审核的企业 */
    private Long enterpriseId;

    // ---------- 提交内容快照 ----------

    private String title;

    private String category;

    /** 品牌，如 Nike */
    private String brandName;

    private String styleTag;

    /** 成色：全新 / 九成新 / 八成新 ... */
    private String conditionLevel;

    /** 期望售价 */
    private BigDecimal price;

    private Integer quantity;

    /** 图片，逗号分隔 */
    private String images;

    private String description;

    // ---------- 审核结果 ----------

    /** 0 待审核 1 已通过 2 已驳回 3 已撤回 */
    private Integer status;

    /** 审核意见 / 驳回原因 */
    private String auditRemark;

    /** 审核人（企业账号 id） */
    private Long auditedBy;

    private LocalDateTime auditedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime returnedAt;
    private String returnTracking;

    /** 审核通过后创建的商品 id */
    private Long productId;

    private LocalDateTime createdAt;
}
