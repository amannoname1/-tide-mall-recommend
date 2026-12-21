package com.tide.product.controller;

import com.tide.common.entity.Brand;
import com.tide.common.entity.Product;
import com.tide.common.result.Result;
import com.tide.product.service.ProductService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 商品接口
 */
@RestController
@RequestMapping("/api/product")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/list")
    public Result<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "12") Integer size,
            @RequestParam(required = false) String styleTag,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sort) {
        return Result.success(productService.page(page, size, styleTag, brandId, category,
                keyword, minPrice, maxPrice, sort));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.success(productService.detail(id));
    }

    @GetMapping("/brands")
    public Result<List<Brand>> brands() {
        return Result.success(productService.brands());
    }

    @GetMapping("/hot")
    public Result<List<Product>> hot(@RequestParam(defaultValue = "8") Integer limit) {
        return Result.success(productService.hot(limit));
    }

    @GetMapping("/style/{styleTag}")
    public Result<List<Product>> byStyle(@PathVariable String styleTag,
                                         @RequestParam(defaultValue = "10") Integer limit) {
        return Result.success(productService.byStyle(styleTag, limit));
    }

    @PostMapping("/save")
    public Result<Void> save(@RequestBody Product product) {
        productService.saveProduct(product);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        productService.removeProduct(id);
        return Result.success();
    }

    @PostMapping("/ids")
    public Result<List<Product>> byIds(@RequestBody List<Long> ids) {
        return Result.success(productService.listByIds(ids));
    }
}
