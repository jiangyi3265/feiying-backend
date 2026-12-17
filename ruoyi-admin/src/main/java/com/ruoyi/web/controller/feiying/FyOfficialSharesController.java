package com.ruoyi.web.controller.feiying;

import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.OfficialShares;

@RestController
@RequestMapping("/feiying/operations/official-shares")
@PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
public class FyOfficialSharesController extends BaseController {
    private final OfficialShares shares;
    public FyOfficialSharesController(OfficialShares shares){this.shares=shares;}
    @GetMapping("/list") public AjaxResult list(HttpServletResponse response){response.setHeader("Cache-Control","no-store");return success(shares.list());}
    @PostMapping("/save") public AjaxResult save(@RequestBody Map<String,Object> body){return success(shares.save(body,getUsername()));}
    @PostMapping("/{id}/action") public AjaxResult action(@PathVariable long id,@RequestBody Map<String,Object> body){shares.action(id,body,getUsername());return success();}
}
