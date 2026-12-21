package com.tide.product.controller;

import com.tide.common.result.Result;
import com.tide.product.service.DropService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/drop")
@RequiredArgsConstructor
public class DropController {
    private final DropService dropService;

    /**
     * 发售列表
     */
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) Integer status) {
        return Result.success(dropService.list(status));
    }

    /**
     * 参与抽签（Redis + Lua 原子防超卖）
     */
    @PostMapping("/participate")
    public Result<Map<String, Object>> participate(@RequestBody Map<String, Object> body) {
        Long dropId = Long.valueOf(body.get("dropId").toString());
        Long userId = Long.valueOf(body.get("userId").toString());
        return Result.success(dropService.participateV2(dropId, userId));
    }

    /**
     * 手动初始化发售名额到 Redis（管理员/运维用）
     */
    @PostMapping("/init/{id}")
    public Result<Void> initStock(@PathVariable Long id) {
        dropService.initStock(id);
        return Result.success();
    }

    /**
     * 查询实时剩余名额
     */
    @GetMapping("/remain/{id}")
    public Result<Integer> remain(@PathVariable Long id) {
        com.tide.common.entity.Drop drop = dropService.getById(id);
        return Result.success(drop == null ? 0 : dropService.remainStock(drop));
    }

    /**
     * 检查是否已参与
     */
    @GetMapping("/check")
    public Result<Boolean> check(@RequestParam Long dropId, @RequestParam Long userId) {
        return Result.success(dropService.hasParticipated(dropId, userId));
    }

    /**
     * 我的抽签
     */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> myDrops(@RequestParam Long userId) {
        return Result.success(dropService.myDrops(userId));
    }

    /**
     * 开奖（管理员）
     */
    @PostMapping("/draw/{id}")
    public Result<Integer> draw(@PathVariable Long id) {
        return Result.success(dropService.draw(id));
    }
    // ---------- 管理端：发布与管理抽签 ----------

    /**
     * 可发起抽签的商品
     */
    @GetMapping("/admin/products")
    public Result<List<com.tide.common.entity.Product>> droppableProducts() {
        return Result.success(dropService.droppableProducts());
    }

    /**
     * 全部抽签（含未开始/已结束）
     */
    @GetMapping("/admin/list")
    public Result<List<Map<String, Object>>> adminList() {
        return Result.success(dropService.adminList());
    }

    /**
     * 发布限量抽签
     */
    @PostMapping("/admin/create")
    public Result<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        Long productId = body.get("productId") == null
                ? null : Long.valueOf(body.get("productId").toString());
        String title = body.get("title") == null ? null : body.get("title").toString();
        Integer totalStock = intv(body, "totalStock");
        Integer startHours = intv(body, "startHours");
        Integer durationHours = intv(body, "durationHours");
        Integer drawDelayHours = intv(body, "drawDelayHours");
        return Result.success(dropService.createDrop(
                productId, title, totalStock, startHours, durationHours, drawDelayHours));
    }

    /**
     * 结束抽签
     */
    @PostMapping("/admin/close")
    public Result<Map<String, Object>> close(@RequestBody Map<String, Object> body) {
        Long dropId = Long.valueOf(body.get("dropId").toString());
        return Result.success(dropService.closeDrop(dropId));
    }

    /**
     * 抽签结果公示（所有人可见，未开奖时不公布名单）
     */
    @GetMapping("/result/{id}")
    public Result<Map<String, Object>> result(@PathVariable Long id,
                                              @RequestParam(required = false) Long userId) {
        return Result.success(dropService.result(id, userId));
    }

    /**
     * 管理员手动开奖（立刻随机产生中签名单）
     */
    @PostMapping("/admin/draw")
    public Result<Map<String, Object>> adminDraw(@RequestBody Map<String, Object> body) {
        Long dropId = Long.valueOf(body.get("dropId").toString());
        int winners = dropService.draw(dropId);
        return Result.success(Map.of(
                "success", true,
                "winnerCount", winners,
                "message", winners > 0 ? ("开奖完成，共 " + winners + " 人中签") : "没有参与者，无法开奖"
        ));
    }
    private Integer intv(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : Integer.valueOf(m.get(k).toString());
    }
}
