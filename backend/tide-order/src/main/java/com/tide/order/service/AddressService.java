package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tide.common.entity.Address;
import com.tide.common.exception.BizException;
import com.tide.order.mapper.AddressMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 收货地址服务。
 *
 * <h3>为什么要强制填地址</h3>
 * 之前下单不需要地址，这是电商流程的硬伤——
 * 商家根本不知道往哪发货。这里补上，并且下单时必须选地址。
 *
 * <h3>默认地址的唯一性</h3>
 * 用户只能有一个默认地址。设为默认时先把其他地址的 is_default 清零，
 * 保证数据不会出现"两个默认地址"的矛盾状态。
 */
@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressMapper addressMapper;

    public List<Address> listByUser(Long userId) {
        return addressMapper.selectList(new LambdaQueryWrapper<Address>()
                .eq(Address::getUserId, userId)
                .orderByDesc(Address::getIsDefault)
                .orderByDesc(Address::getCreatedAt));
    }

    /**
     * 新增地址
     */
    @Transactional
    public Address create(Long userId, Address a) {
        validate(a);

        // 用户的第一个地址自动设为默认
        Long cnt = addressMapper.selectCount(
                new LambdaQueryWrapper<Address>().eq(Address::getUserId, userId));
        boolean first = (cnt == null || cnt == 0);

        a.setId(null);
        a.setUserId(userId);
        a.setIsDefault(first || (a.getIsDefault() != null && a.getIsDefault() == 1) ? 1 : 0);
        addressMapper.insert(a);

        if (a.getIsDefault() == 1) {
            clearOtherDefaults(userId, a.getId());
        }
        return a;
    }

    /**
     * 修改地址
     */
    @Transactional
    public Address update(Long userId, Long id, Address a) {
        Address exist = addressMapper.selectById(id);
        if (exist == null || !exist.getUserId().equals(userId)) {
            throw new BizException(404, "地址不存在");
        }
        validate(a);

        exist.setReceiver(a.getReceiver());
        exist.setPhone(a.getPhone());
        exist.setProvince(a.getProvince());
        exist.setCity(a.getCity());
        exist.setDistrict(a.getDistrict());
        exist.setDetail(a.getDetail());
        if (a.getIsDefault() != null && a.getIsDefault() == 1) {
            exist.setIsDefault(1);
        }
        addressMapper.updateById(exist);

        if (exist.getIsDefault() != null && exist.getIsDefault() == 1) {
            clearOtherDefaults(userId, id);
        }
        return exist;
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Address exist = addressMapper.selectById(id);
        if (exist == null || !exist.getUserId().equals(userId)) {
            throw new BizException(404, "地址不存在");
        }
        addressMapper.deleteById(id);
    }

    /**
     * 设为默认地址
     */
    @Transactional
    public void setDefault(Long userId, Long id) {
        Address exist = addressMapper.selectById(id);
        if (exist == null || !exist.getUserId().equals(userId)) {
            throw new BizException(404, "地址不存在");
        }
        cleanAll(userId);
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getId, id)
                .set(Address::getIsDefault, 1));
    }

    /**
     * 下单时取地址，并做归属校验
     */
    public Address getForOrder(Long userId, Long addressId) {
        if (addressId == null) {
            throw new BizException(400, "请选择收货地址");
        }
        Address a = addressMapper.selectById(addressId);
        if (a == null || !a.getUserId().equals(userId)) {
            throw new BizException(400, "收货地址无效");
        }
        return a;
    }

    private void clearOtherDefaults(Long userId, Long exceptId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId)
                .ne(Address::getId, exceptId)
                .set(Address::getIsDefault, 0));
    }

    private void cleanAll(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<Address>()
                .eq(Address::getUserId, userId)
                .set(Address::getIsDefault, 0));
    }

    private void validate(Address a) {
        if (!StringUtils.hasText(a.getReceiver())) {
            throw new BizException(400, "请填写收货人");
        }
        if (!StringUtils.hasText(a.getPhone())) {
            throw new BizException(400, "请填写手机号");
        }
        if (!a.getPhone().trim().matches("^1[3-9]\\d{9}$")) {
            throw new BizException(400, "手机号格式不正确");
        }
        if (!StringUtils.hasText(a.getProvince()) || !StringUtils.hasText(a.getCity())
                || !StringUtils.hasText(a.getDistrict())) {
            throw new BizException(400, "请选择省市区");
        }
        if (!StringUtils.hasText(a.getDetail()) || a.getDetail().trim().length() < 5) {
            throw new BizException(400, "详细地址至少 5 个字");
        }
    }
}