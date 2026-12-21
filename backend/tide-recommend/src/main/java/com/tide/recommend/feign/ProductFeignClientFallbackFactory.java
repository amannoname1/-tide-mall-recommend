package com.tide.recommend.feign;

import com.tide.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * 商品服务调用失败的降级工厂。
 *
 * <p>熔断/超时/服务下线时触发：返回一个"查不到商品"的空结果，
 * 让推荐服务跳过该商品的校验而不是抛异常中断整个推荐流程。
 * 这是微服务"故障隔离"的落地体现 —— 依赖方挂掉不应拖垮调用方。
 */
@Slf4j
@Component
public class ProductFeignClientFallbackFactory implements FallbackFactory<ProductFeignClient> {

    @Override
    public ProductFeignClient create(Throwable cause) {
        log.warn("调用 tide-product 失败，触发降级: {}", cause == null ? "未知原因" : cause.getMessage());
        return id -> Result.success(null);
    }
}