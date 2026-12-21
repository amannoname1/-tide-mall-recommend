package com.tide.order.controller;

import com.tide.common.entity.Address;
import com.tide.common.result.Result;
import com.tide.order.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 收货地址接口。
 */
@RestController
@RequestMapping("/api/address")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping("/list")
    public Result<List<Address>> list(@RequestParam Long userId) {
        return Result.success(addressService.listByUser(userId));
    }

    @PostMapping("/create")
    public Result<Address> create(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        return Result.success(addressService.create(userId, toEntity(body)));
    }

    @PutMapping("/update")
    public Result<Address> update(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long id = Long.valueOf(body.get("id").toString());
        return Result.success(addressService.update(userId, id, toEntity(body)));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, @RequestParam Long userId) {
        addressService.delete(userId, id);
        return Result.success();
    }

    @PostMapping("/default")
    public Result<Void> setDefault(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(body.get("userId").toString());
        Long id = Long.valueOf(body.get("id").toString());
        addressService.setDefault(userId, id);
        return Result.success();
    }

    private Address toEntity(Map<String, Object> body) {
        Address a = new Address();
        a.setReceiver(str(body, "receiver"));
        a.setPhone(str(body, "phone"));
        a.setProvince(str(body, "province"));
        a.setCity(str(body, "city"));
        a.setDistrict(str(body, "district"));
        a.setDetail(str(body, "detail"));
        Object d = body.get("isDefault");
        a.setIsDefault(d == null ? 0 : Integer.valueOf(d.toString()));
        return a;
    }

    private String str(Map<String, Object> m, String k) {
        return m.get(k) == null ? null : m.get(k).toString();
    }
}