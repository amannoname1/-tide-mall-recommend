package com.tide.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品鉴定证书（仿得物"鉴定溯源"机制）。
 *
 * <p>每张证书对应一个鉴定码，买家可凭码查询真伪。
 * {@code signHash} 是对关键字段做哈希得到的签名，
 * 用于校验证书内容在写入后未被篡改。
 */
@Data
@TableName("t_product_cert")
public class ProductCert {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外展示的鉴定码，如 TIDE-A7F3-9K2M */
    private String certNo;

    private Long productId;

    private Long orderId;

    private String batchNo;

    /** 1 正品 / 0 存疑 */
    private Integer result;

    private String inspector;

    private String material;

    private String remark;

    /** 内容签名，防篡改 */
    private String signHash;

    private LocalDateTime verifiedAt;
}