package com.ruoyi.web.controller.app;

import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.OfficialShares;

@Anonymous
@RestController
public class AppOfficialSharesController {
    private final OfficialShares shares;
    public AppOfficialSharesController(OfficialShares shares){this.shares=shares;}
    @GetMapping("/app/operations/official-shares")
    public AjaxResult get(@RequestParam long activityId,@RequestParam(defaultValue="0") long beforeId,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return AjaxResult.success(shares.published(activityId,beforeId));}
}
