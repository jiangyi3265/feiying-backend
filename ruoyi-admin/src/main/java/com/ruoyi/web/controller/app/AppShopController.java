package com.ruoyi.web.controller.app;

import java.util.Map;
import javax.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.dto.ShopOrderRequest;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.service.ShopService;

@Anonymous @RestController @RequestMapping("/app/shop")
public class AppShopController {
    @Autowired private ShopService shop;
    @Autowired private com.ruoyi.feiying.operations.OperationsPayments payments;
    @Autowired private AppTokenService tokens;
    @GetMapping("/stock/{id}") public AjaxResult stock(@PathVariable Long id) { return AjaxResult.success(shop.stock(id)); }
    @GetMapping("/orders") public AjaxResult list(@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="20") int pageSize,@RequestParam(required=false) String status) { return AjaxResult.success(shop.list(tokens.currentMemberId(),status,pageNum,pageSize)); }
    @GetMapping("/orders/{id}") public AjaxResult detail(@PathVariable Long id) { return AjaxResult.success(shop.detail(id,tokens.currentMemberId())); }
    @PostMapping("/orders") public AjaxResult create(@Valid @RequestBody ShopOrderRequest body) { return AjaxResult.success(shop.create(tokens.currentMemberId(),body)); }
    @PostMapping("/basket/orders") public AjaxResult basket(@Valid @RequestBody com.ruoyi.feiying.domain.dto.ShopBasketRequest body) { return AjaxResult.success(shop.createBasket(tokens.currentMemberId(),body)); }
    @PostMapping("/orders/{id}/cancel") public AjaxResult cancel(@PathVariable Long id) { payments.cancel(tokens.currentMemberId(),"SHOP",id);return AjaxResult.success(shop.detail(id,tokens.currentMemberId())); }
    @PostMapping("/orders/{id}/receive") public AjaxResult receive(@PathVariable Long id) { return AjaxResult.success(shop.complete(id,tokens.currentMemberId())); }
    @PostMapping("/orders/{id}/refund") public AjaxResult refund(@PathVariable Long id,@RequestBody Map<String,String> body) { return AjaxResult.success(shop.refund(id,tokens.currentMemberId(),body.get("reason"))); }
    @PostMapping("/orders/{id}/pay") public AjaxResult pay(@PathVariable Long id) {
        shop.detail(id,tokens.currentMemberId());
        return AjaxResult.success(payments.prepare(tokens.currentMemberId(),"SHOP",id));
    }
}
