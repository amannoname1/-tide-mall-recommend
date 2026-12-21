package com.tide.recommend.feign;

import com.tide.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.Map;

/**
 * 商品服务 Feign 客户端。
 *
 * <p>这是本项目真正落地的服务间调用：推荐服务通过注册中心发现 tide-product，
 * 用声明式 HTTP 调用获取商品详情，体现微服务的服务发现与解耦，
 * 而不是所有服务各查各的库。
 *
 * <p>配合 {@link ProductFeignClientFallbackFactory} 实现熔断降级：
 * 商品服务不可用时返回空结果，由推荐服务自身的兜底逻辑继续工作，首页不会白屏。
 */
@FeignClient(name = "tide-product", path = "/api/product",
        fallbackFactory = ProductFeignClientFallbackFactory.class)
public interface ProductFeignClient {

    /**
     * 查询商品详情
     */
    @GetMapping("/{id}")
    Result<Map<String, Object>> detail(@PathVariable("id") Long id);
}