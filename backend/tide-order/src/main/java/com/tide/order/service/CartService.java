package com.tide.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.tide.common.entity.CartItem;
import com.tide.common.entity.Product;
import com.tide.common.entity.ProductSize;
import com.tide.common.exception.BizException;
import com.tide.order.mapper.CartItemMapper;
import com.tide.order.mapper.ProductMapper;
import com.tide.order.mapper.OrderSizeMapper;
import com.tide.order.vo.CartItemVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 购物车服务
 */
@Service
public class CartService extends ServiceImpl<CartItemMapper, CartItem> {

    private final ProductMapper productMapper;
    private final OrderSizeMapper sizeMapper;

    public CartService(ProductMapper productMapper, OrderSizeMapper sizeMapper) {
        this.productMapper = productMapper;
        this.sizeMapper = sizeMapper;
    }

    /**
     * 加入购物车
     *
     * <p>累加语义：已在车里则数量相加。这里同时做库存校验，
     * 避免用户反复加购把数量堆到超过库存（下单时才失败，体验很差）。
     */
    @Transactional
    public void add(Long userId, Long productId, Integer quantity, String sizeLabel) {
        Product product = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getId, productId).last("FOR UPDATE"));
        if (product == null || product.getStatus() != 1) {
            throw new BizException(400, "商品不存在或已下架");
        }
        if (quantity == null || quantity < 1) {
            throw new BizException(400, "数量至少为 1");
        }

        String size = sizeLabel == null ? "" : sizeLabel.trim();
        int stock = stockFor(product, size);
        CartItem exist = getOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getProductId, productId)
                .eq(CartItem::getSizeLabel, size).orderByAsc(CartItem::getId).last("LIMIT 1"));

        long finalQty = (long) quantity + (exist == null ? 0 : exist.getQuantity());

        if (stock <= 0) {
            throw new BizException(400, "该商品已售罄");
        }
        if (finalQty > stock) {
            // 明确告知库存上限，并夹到上限，而不是直接报错丢弃操作
            throw new BizException(400,
                    "库存不足，该商品最多可购买 " + stock + " 件（购物车已有 "
                            + (exist == null ? 0 : exist.getQuantity()) + " 件）");
        }

        if (exist != null) {
            exist.setQuantity((int) finalQty);
            updateById(exist);
        } else {
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(productId);
            item.setSizeLabel(size);
            item.setQuantity((int) finalQty);
            item.setSelected(1);
            save(item);
        }
    }

    /**
     * 直接设置购物车某商品的数量（用于购物车页面修改数量）。
     *
     * <p>与 {@link #add} 的区别是<b>覆盖</b>而非累加，
     * 否则在购物车里点 + 号会变成翻倍增长。
     * 同样受库存约束，超限抛业务异常让前端提示。
     */
    public int updateQuantity(Long userId, Long cartId, Integer quantity) {
        CartItem item = getById(cartId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BizException(404, "购物车中没有该商品");
        }
        Product product = productMapper.selectById(item.getProductId());
        if (product == null) {
            throw new BizException(400, "商品不存在");
        }
        if (quantity == null || quantity < 1) {
            throw new BizException(400, "数量至少为 1");
        }
        int stock = stockFor(product, item.getSizeLabel());
        if (quantity > stock) {
            throw new BizException(400, "库存不足，最多可购买 " + stock + " 件");
        }
        item.setQuantity(quantity);
        updateById(item);
        return quantity;
    }

    /**
     * 购物车列表（含商品信息）
     */
    public List<CartItemVO> listByUser(Long userId) {
        List<CartItem> items = list(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .orderByDesc(CartItem::getCreatedAt));
        return items.stream().map(item -> {
            CartItemVO vo = new CartItemVO();
            BeanUtils.copyProperties(item, vo);
            Product product = productMapper.selectById(item.getProductId());
            if (product != null) {
                vo.setProductName(product.getName());
                vo.setProductImage(product.getImage());
                vo.setPrice(product.getPrice());
                try {
                    vo.setStock(stockFor(product, item.getSizeLabel()));
                } catch (BizException e) {
                    vo.setStock(0);
                }
                vo.setStyleTag(product.getStyleTag());
            }
            return vo;
        }).toList();
    }

    int stockFor(Product product, String size) {
        int stock = product.getStock() == null ? 0 : product.getStock();
        var sizes = new LambdaQueryWrapper<ProductSize>().eq(ProductSize::getProductId, product.getId());
        if (size == null || size.isBlank()) {
            if (sizeMapper.exists(sizes)) {
                throw new BizException(400, "请选择尺码后重新加入购物车");
            }
            return stock;
        }
        ProductSize variant = sizeMapper.selectOne(sizes.eq(ProductSize::getSizeLabel, size));
        if (variant == null) {
            throw new BizException(400, "该尺码不可购买，请重新选择");
        }
        return Math.min(stock, variant.getStock() == null ? 0 : variant.getStock());
    }

    public void remove(Long userId, Long cartItemId) {
        remove(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getId, cartItemId)
                .eq(CartItem::getUserId, userId));
    }
}
