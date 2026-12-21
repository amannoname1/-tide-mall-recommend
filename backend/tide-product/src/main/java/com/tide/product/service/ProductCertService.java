package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tide.common.entity.Product;
import com.tide.common.entity.ProductCert;
import com.tide.product.mapper.ProductCertMapper;
import com.tide.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品鉴定与溯源（仿得物"先鉴定后发货"的信任机制）。
 *
 * <h3>设计要点</h3>
 * <ol>
 *   <li><b>鉴定码唯一且不可猜测</b>：用 SecureRandom 生成，
 *       避免被枚举出别人的证书内容。</li>
 *   <li><b>内容签名防篡改</b>：把商品ID/鉴定师/材质/结论等字段拼接后做 SHA-256，
 *       查询时重新计算并比对。一旦有人直接改数据库，
 *       签名对不上，前端会明确提示"证书异常"。这是本功能的创新点。</li>
 *   <li><b>查询不要求登录</b>：鉴定是公开可验证的能力，
 *       买家拿到实物后无需登录即可扫码验真，符合得物实际流程。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductCertService {

    private final ProductCertMapper certMapper;
    private final ProductMapper productMapper;

    /** 排除易混淆字符（0/O、1/I），方便口头报码 */
    private static final char[] CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 为商品生成一张鉴定证书
     */
    @Transactional
    public ProductCert issue(Long productId, Long orderId, String inspector,
                             String material, String remark) {
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new IllegalArgumentException("商品不存在");
        }

        ProductCert cert = new ProductCert();
        cert.setCertNo(generateCertNo());
        cert.setProductId(productId);
        cert.setOrderId(orderId);
        cert.setBatchNo("B" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")));
        cert.setResult(1);
        cert.setInspector(StringUtils.hasText(inspector) ? inspector : "TIDE 鉴定中心");
        cert.setMaterial(StringUtils.hasText(material) ? material : p.getDescription());
        cert.setRemark(remark);
        // 关键：截断到秒。
        // MySQL 的 DATETIME 默认不保存小数秒，若这里带毫秒，
        // 写库再读回来后时间值就变了，导致签名永远校验失败。
        cert.setVerifiedAt(LocalDateTime.now().withNano(0));

        // 先插入（此时还没有签名），再按库中真实值计算并回写签名。
        // 这样保证"签名基于的字段"与"后续查询读到的字段"完全一致。
        cert.setSignHash(null);
        certMapper.insert(cert);

        cert.setSignHash(sign(cert));
        certMapper.updateById(cert);

        log.info("已签发鉴定证书: certNo={}, productId={}", cert.getCertNo(), productId);
        return cert;
    }

    /**
     * 按鉴定码查询（公开接口，用于验真）
     *
     * @return 含 product 信息与 signatureValid 校验结果
     */
    public Map<String, Object> verify(String certNo) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (!StringUtils.hasText(certNo)) {
            result.put("found", false);
            result.put("message", "请输入鉴定码");
            return result;
        }

        String normalized = certNo.trim().toUpperCase().replace(" ", "");
        ProductCert cert = certMapper.selectOne(
                new LambdaQueryWrapper<ProductCert>().eq(ProductCert::getCertNo, normalized));
        if (cert == null) {
            result.put("found", false);
            result.put("message", "未查到该鉴定码，请核对后重试或联系客服");
            return result;
        }

        // 重新计算签名并比对，判断记录是否被篡改
        boolean valid = sign(cert).equals(cert.getSignHash());

        Product p = productMapper.selectById(cert.getProductId());
        result.put("found", true);
        result.put("signatureValid", valid);
        result.put("cert", cert);
        result.put("product", p);
        result.put("message", valid ? "鉴定信息真实有效" : "证书签名校验失败，内容可能已被篡改");
        return result;
    }

    /**
     * 某商品的全部鉴定记录
     */
    public List<ProductCert> listByProduct(Long productId) {
        return certMapper.selectList(new LambdaQueryWrapper<ProductCert>()
                .eq(ProductCert::getProductId, productId)
                .orderByDesc(ProductCert::getVerifiedAt));
    }

    /**
     * 商品详情页展示用的鉴定摘要
     */
    public Map<String, Object> summary(Long productId) {
        List<ProductCert> list = listByProduct(productId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("verified", !list.isEmpty());
        m.put("count", list.size());
        if (!list.isEmpty()) {
            ProductCert latest = list.get(0);
            m.put("inspector", latest.getInspector());
            m.put("verifiedAt", latest.getVerifiedAt());
            m.put("certNo", latest.getCertNo());
        }
        return m;
    }

    /**
     * 为所有上架商品批量签发证书（仅当某商品还没有证书时）
     */
    @Transactional
    public int issueAll() {
        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>().eq(Product::getStatus, 1));
        int created = 0;
        for (Product p : products) {
            Long exists = certMapper.selectCount(
                    new LambdaQueryWrapper<ProductCert>().eq(ProductCert::getProductId, p.getId()));
            if (exists != null && exists > 0) {
                continue;
            }
            issue(p.getId(), null, "TIDE 鉴定中心", p.getDescription(), "平台批次鉴定");
            created++;
        }
        return created;
    }

    // ==================== 内部方法 ====================

    /**
     * 生成鉴定码：TIDE-XXXX-XXXX
     */
    private String generateCertNo() {
        StringBuilder sb = new StringBuilder("TIDE-");
        for (int i = 0; i < 8; i++) {
            if (i == 4) {
                sb.append('-');
            }
            sb.append(CHARS[RANDOM.nextInt(CHARS.length)]);
        }
        return sb.toString();
    }

    /**
     * 内容签名：对关键字段做 SHA-256。
     *
     * <p>注意两点（都踩过坑）：
     * <ol>
     *   <li>字段拼接顺序必须固定，否则同一张证书每次算出的签名都不同；</li>
     *   <li>时间必须用<b>固定格式</b>输出到秒。直接 {@code toString()} 会因
     *       LocalDateTime 精度差异（毫秒/纳秒）导致签名不稳定。</li>
     * </ol>
     */
    private String sign(ProductCert c) {
        String verified = c.getVerifiedAt() == null ? ""
                : c.getVerifiedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String raw = String.join("|",
                String.valueOf(c.getCertNo()),
                String.valueOf(c.getProductId()),
                String.valueOf(c.getResult()),
                String.valueOf(c.getInspector()),
                String.valueOf(c.getMaterial()),
                verified);
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            log.error("鉴定证书签名失败", e);
            return null;
        }
    }
}