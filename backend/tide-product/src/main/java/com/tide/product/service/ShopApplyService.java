package com.tide.product.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Shop;
import com.tide.common.entity.ShopApply;
import com.tide.common.entity.User;
import com.tide.common.exception.BizException;
import com.tide.product.mapper.ShopApplyMapper;
import com.tide.product.mapper.ShopMapper;
import com.tide.product.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开店申请服务。
 *
 * <h3>三级角色如何形成</h3>
 * <pre>
 * 普通用户(role=0) ──申请开店──▶ 管理员审核 ──通过──▶ 商家(role=2)
 *                                └──拒绝──▶ 仍是普通用户，可重新申请
 * </pre>
 * 审核通过时会自动完成三件事：
 * <ol>
 *   <li>创建店铺（t_shop）；</li>
 *   <li>把用户角色升级为商家（role=2）；</li>
 *   <li>回填申请的 shop_id，便于追溯。</li>
 * </ol>
 * 整个过程在一个事务里，不会出现"角色升级了但店没建好"的中间态。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopApplyService {

    private final ShopApplyMapper applyMapper;
    private final ShopMapper shopMapper;
    private final UserMapper userMapper;

    /**
     * 提交开店申请
     */
    @Transactional
    public Map<String, Object> apply(Long userId, String shopName, String shopDesc,
                                     String contactPhone, String location) {
        if (!StringUtils.hasText(shopName) || shopName.trim().length() < 2) {
            throw new BizException(400, "店铺名至少 2 个字");
        }
        if (shopName.trim().length() > 50) {
            throw new BizException(400, "店铺名不能超过 50 个字");
        }
        if (!StringUtils.hasText(contactPhone)
                || !contactPhone.trim().matches("^1[3-9]\\d{9}$")) {
            throw new BizException(400, "请填写正确的联系电话");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(404, "用户不存在");
        }
        if (user.getRole() != null && user.getRole() >= 2) {
            throw new BizException(400, "你已经是商家，无需重复申请");
        }

        // 已有待审核申请时不允许重复提交
        Long pending = applyMapper.selectCount(new LambdaQueryWrapper<ShopApply>()
                .eq(ShopApply::getUserId, userId)
                .eq(ShopApply::getStatus, 0));
        if (pending != null && pending > 0) {
            throw new BizException(400, "你已提交申请，请等待管理员审核");
        }

        // 店铺名重名检查
        Long dupApply = applyMapper.selectCount(new LambdaQueryWrapper<ShopApply>()
                .eq(ShopApply::getShopName, shopName.trim())
                .eq(ShopApply::getStatus, 1));
        Long dupShop = shopMapper.selectCount(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getName, shopName.trim()));
        if ((dupApply != null && dupApply > 0) || (dupShop != null && dupShop > 0)) {
            throw new BizException(400, "该店铺名已被使用，请换一个");
        }

        ShopApply a = new ShopApply();
        a.setUserId(userId);
        a.setShopName(shopName.trim());
        a.setShopDesc(StringUtils.hasText(shopDesc) ? shopDesc.trim() : null);
        a.setContactPhone(contactPhone.trim());
        a.setLocation(StringUtils.hasText(location) ? location.trim() : null);
        a.setStatus(0);
        applyMapper.insert(a);

        return Map.of("success", true, "message", "申请已提交，请等待管理员审核", "applyId", a.getId());
    }

    /**
     * 我的申请记录
     */
    public List<Map<String, Object>> myApplies(Long userId) {
        List<ShopApply> rows = applyMapper.selectList(new LambdaQueryWrapper<ShopApply>()
                .eq(ShopApply::getUserId, userId)
                .orderByDesc(ShopApply::getCreatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (ShopApply a : rows) {
            out.add(toVO(a));
        }
        return out;
    }

    /**
     * 管理员：待审核列表 / 全部列表
     */
    public List<Map<String, Object>> listAll(Integer status) {
        LambdaQueryWrapper<ShopApply> qw = new LambdaQueryWrapper<>();
        if (status != null) {
            qw.eq(ShopApply::getStatus, status);
        }
        qw.orderByAsc(ShopApply::getStatus).orderByDesc(ShopApply::getCreatedAt);

        List<ShopApply> rows = applyMapper.selectList(qw);
        List<Map<String, Object>> out = new ArrayList<>();
        for (ShopApply a : rows) {
            Map<String, Object> m = toVO(a);
            User u = userMapper.selectById(a.getUserId());
            m.put("applicant", u == null ? "未知" :
                    (StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getUsername()));
            m.put("applicantId", a.getUserId());
            out.add(m);
        }
        return out;
    }

    /**
     * 管理员审核开店申请。
     *
     * @param pass false 为拒绝，需给理由
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> audit(Long applyId, boolean pass, String reason) {
        ShopApply a = applyMapper.selectById(applyId);
        if (a == null) {
            throw new BizException(404, "申请不存在");
        }
        if (a.getStatus() != 0) {
            throw new BizException(400, "该申请已处理");
        }

        User user = userMapper.selectById(a.getUserId());
        if (user == null) {
            throw new BizException(404, "申请人不存在");
        }

        if (!pass) {
            applyMapper.update(null, new LambdaUpdateWrapper<ShopApply>()
                    .eq(ShopApply::getId, applyId)
                    .set(ShopApply::getStatus, 2)
                    .set(ShopApply::getRejectReason, StringUtils.hasText(reason) ? reason.trim() : "不符合开店条件")
                    .set(ShopApply::getAuditedAt, LocalDateTime.now()));
            return Map.of("success", true, "message", "已拒绝该申请");
        }

        // ---------- 通过：建店 + 升级角色 ----------
        Shop shop = new Shop();
        shop.setName(a.getShopName());
        shop.setDescription(a.getShopDesc());
        shop.setShopType(1);           // 个人卖家店
        shop.setOwnerId(a.getUserId());
        shop.setOwnerName(StringUtils.hasText(user.getNickname())
                ? user.getNickname() : user.getUsername());
        shop.setContactPhone(a.getContactPhone());
        shop.setLocation(a.getLocation());
        shop.setProductCount(0);
        shop.setFollowerCount(0);
        shop.setFoundedYear(LocalDateTime.now().getYear());
        shop.setStatus(1);
        // 默认用占位图，商家后续可自行替换
        shop.setLogo("/img/1.png");
        shop.setBanner("/img/1.png");
        shopMapper.insert(shop);

        // 角色升级：0 普通用户 → 2 商家
        User upd = new User();
        upd.setId(a.getUserId());
        upd.setRole(2);
        userMapper.updateById(upd);

        applyMapper.update(null, new LambdaUpdateWrapper<ShopApply>()
                .eq(ShopApply::getId, applyId)
                .set(ShopApply::getStatus, 1)
                .set(ShopApply::getShopId, shop.getId())
                .set(ShopApply::getAuditedAt, LocalDateTime.now()));

        log.info("开店申请通过 applyId={} userId={} shopId={}", applyId, a.getUserId(), shop.getId());

        return Map.of("success", true, "message", "已通过，该用户已成为商家", "shopId", shop.getId());
    }

    /**
     * 商家查看自己的店铺
     */
    public Shop myShop(Long ownerId) {
        return shopMapper.selectOne(new LambdaQueryWrapper<Shop>()
                .eq(Shop::getOwnerId, ownerId)
                .last("LIMIT 1"));
    }

    private Map<String, Object> toVO(ShopApply a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("userId", a.getUserId());
        m.put("shopName", a.getShopName());
        m.put("shopDesc", a.getShopDesc());
        m.put("contactPhone", a.getContactPhone());
        m.put("location", a.getLocation());
        m.put("status", a.getStatus());
        m.put("rejectReason", a.getRejectReason());
        m.put("shopId", a.getShopId());
        m.put("createdAt", a.getCreatedAt());
        m.put("auditedAt", a.getAuditedAt());
        return m;
    }
}