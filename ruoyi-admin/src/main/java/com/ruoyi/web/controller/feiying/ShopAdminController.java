package com.ruoyi.web.controller.feiying;

import javax.validation.Valid;
import javax.validation.constraints.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.service.ShopService;

@RestController @RequestMapping("/feiying/shop")
public class ShopAdminController extends BaseController {
    @Autowired private ShopService shop;
    public static class StockChange {
        @NotNull public Integer delta;
        @NotBlank @Size(min=8,max=64) public String requestId;
        @NotBlank @Size(max=200) public String reason;
    }
    public static class Shipment {
        @NotBlank @Size(max=80) public String carrier;
        @NotBlank @Size(max=80) public String trackingNo;
    }
    @PreAuthorize("@ss.hasPermi('feiying:product:list')") @GetMapping("/stock/{id}")
    public AjaxResult stock(@PathVariable Long id) { return AjaxResult.success(shop.stock(id)); }
    @PreAuthorize("@ss.hasPermi('feiying:product:edit')") @PostMapping("/stock/{id}")
    public AjaxResult adjust(@PathVariable Long id,@Valid @RequestBody StockChange body) { return AjaxResult.success(shop.adjust(id,body.delta,body.requestId,body.reason,getUsername())); }
    @PreAuthorize("@ss.hasPermi('feiying:shopOrder:list')") @GetMapping("/orders")
    public AjaxResult list(@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String status) { return AjaxResult.success(shop.list(null,status,pageNum,pageSize)); }
    @PreAuthorize("@ss.hasPermi('feiying:shopOrder:list')") @GetMapping("/orders/{id}")
    public AjaxResult detail(@PathVariable Long id) { return AjaxResult.success(shop.detail(id,null)); }
    @PreAuthorize("@ss.hasPermi('feiying:shopOrder:edit')") @PostMapping("/orders/{id}/ship")
    public AjaxResult ship(@PathVariable Long id,@Valid @RequestBody Shipment body) { return AjaxResult.success(shop.ship(id,body.carrier,body.trackingNo,getUsername())); }
}
