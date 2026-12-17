package com.ruoyi.web.controller.app;

import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.operations.CommerceProfile;

@Anonymous @RestController @RequestMapping("/app/shop")
public class AppCommerceProfileController {
    private final CommerceProfile profile; private final AppTokenService tokens;
    public AppCommerceProfileController(CommerceProfile profile,AppTokenService tokens){this.profile=profile;this.tokens=tokens;}
    @GetMapping("/addresses") public AjaxResult addresses(HttpServletResponse response){response.setHeader("Cache-Control","no-store");return AjaxResult.success(profile.addresses(tokens.currentMemberId()));}
    @PostMapping("/addresses") public AjaxResult save(@RequestBody Map<String,Object> body){return AjaxResult.success(profile.save(tokens.currentMemberId(),body));}
    @DeleteMapping("/addresses/{id}") public AjaxResult remove(@PathVariable long id){profile.remove(tokens.currentMemberId(),id);return AjaxResult.success();}
    @GetMapping("/stores") public AjaxResult stores(){return AjaxResult.success(profile.stores());}
    @GetMapping("/stores/{id}") public AjaxResult store(@PathVariable long id){return AjaxResult.success(profile.store(id));}
}
