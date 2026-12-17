package com.ruoyi.web.controller.app;
import java.util.*;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.*;
import com.ruoyi.feiying.service.AppTokenService;
@Anonymous @RestController @RequestMapping("/app/operations")
public class AppScopeController {
 private final OperationsExpansion extra;private final OperationsService service;private final AppTokenService tokens;private final OperationsFiles files;
 public AppScopeController(OperationsExpansion extra,OperationsService service,AppTokenService tokens,OperationsFiles files){this.extra=extra;this.service=service;this.tokens=tokens;this.files=files;}
 @org.springframework.beans.factory.annotation.Autowired private ShopOperations commerce;
 @GetMapping("/shop/offers") public AjaxResult offers(){return AjaxResult.success(commerce.offers());}
 @GetMapping("/shop/cart") public AjaxResult cart(){return AjaxResult.success(commerce.cart(member()));}
 @PostMapping("/shop/cart") public AjaxResult cart(@RequestBody Map<String,Object>b){commerce.cart(member(),b);return AjaxResult.success();}
 @GetMapping("/community/activity/{id}") public AjaxResult footprints(@PathVariable long id){return AjaxResult.success(extra.footprints(id));}
 @GetMapping("/shop/quote/{id}") public AjaxResult quote(@PathVariable long id){return AjaxResult.success(commerce.quote(member(),id));}
 @GetMapping("/shop/subscription") public AjaxResult subscription(){return AjaxResult.success(commerce.subscribed(member()));}
 @PostMapping("/shop/subscription") public AjaxResult subscribe(@RequestBody Map<String,Object>b){commerce.subscribe(member(),OperationsValues.flag(b,"enabled"));return AjaxResult.success();}
 @GetMapping("/gifts") public AjaxResult gifts(){return AjaxResult.success(commerce.gifts(member()));}
 @PostMapping("/gifts") public AjaxResult gift(@RequestBody Map<String,Object>b){commerce.claimGift(member(),b);return AjaxResult.success();}
 private long member(){return tokens.currentMemberId();}
 @PostMapping("/bookings/{id}/edit") public AjaxResult edit(@PathVariable long id,@RequestBody Map<String,Object>b){return AjaxResult.success(service.editBooking(member(),id,b));}
 @PostMapping("/bookings/{id}/cancel-participation") public AjaxResult cancelParticipation(@PathVariable long id,@RequestBody Map<String,Object>b){return AjaxResult.success(extra.cancelParticipation(member(),id,b));}
 @PostMapping("/bookings/{id}/refund") public AjaxResult refund(@PathVariable long id,@RequestBody Map<String,Object>b){return AjaxResult.success(extra.requestRefund(member(),id,b));}
 @PostMapping("/leader/trips/{id}/accept") public AjaxResult accept(@PathVariable long id){extra.accept(member(),id);return AjaxResult.success();}
 @PostMapping("/leader/trips/{id}/completion") public AjaxResult complete(@PathVariable long id,@RequestBody Map<String,Object>b){extra.completion(member(),id,b);return AjaxResult.success();}
 @GetMapping("/leader/activities") public AjaxResult activities(){return AjaxResult.success(extra.leaderActivities(member()));}
 @GetMapping("/leader/drafts") public AjaxResult drafts(){return AjaxResult.success(extra.drafts(member()));}
 @PostMapping("/leader/drafts") public AjaxResult draft(@RequestBody Map<String,Object>b){return AjaxResult.success(extra.draft(member(),b));}
 @GetMapping("/community") public AjaxResult community(@RequestParam(required=false)Long parent){return AjaxResult.success(extra.community(parent));}
 @GetMapping("/community/mine") public AjaxResult mine(){return AjaxResult.success(extra.myPosts(member()));}
 @PostMapping("/community") public AjaxResult post(@RequestBody Map<String,Object>b){return AjaxResult.success(extra.post(member(),b));}
 @PostMapping("/community/{id}/remove") public AjaxResult remove(@PathVariable long id){extra.removePost(member(),id);return AjaxResult.success();}
 @GetMapping("/community/{post}/image/{file}") public byte[] image(@PathVariable long post,@PathVariable String file,HttpServletResponse response){Map<String,Object> f=extra.communityImage(post,file);response.setHeader("Cache-Control","no-store");response.setHeader("X-Content-Type-Options","nosniff");response.setContentType(OperationsValues.text(f,"media_type"));return files.bytes(f);}
}
