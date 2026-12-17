package com.ruoyi.web.controller.feiying;

import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.domain.dto.FootprintRequest;
import com.ruoyi.feiying.service.FootprintService;

@RestController
public class FootprintController extends BaseController {
    private final FootprintService footprints;
    public FootprintController(FootprintService footprints) { this.footprints=footprints; }
    @Anonymous @GetMapping("/app/activity/{activityId}/footprints")
    public AjaxResult published(@PathVariable Long activityId,@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize) {
        return success(footprints.list(activityId,true,pageNum,pageSize));
    }
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @GetMapping("/feiying/activity/{activityId}/footprints")
    public AjaxResult list(@PathVariable Long activityId,@RequestParam(defaultValue="1") int pageNum,@RequestParam(defaultValue="10") int pageSize) {
        return success(footprints.list(activityId,false,pageNum,pageSize));
    }
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="活动足迹",businessType=BusinessType.INSERT)
    @PostMapping("/feiying/activity/{activityId}/footprints")
    public AjaxResult create(@PathVariable Long activityId,@Valid @RequestBody FootprintRequest body) { return success(footprints.create(activityId,body,getUsername())); }
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="活动足迹",businessType=BusinessType.UPDATE)
    @PutMapping("/feiying/activity/{activityId}/footprints/{id}")
    public AjaxResult update(@PathVariable Long activityId,@PathVariable Long id,@Valid @RequestBody FootprintRequest body) { footprints.update(activityId,id,body,getUsername()); return success(); }
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="活动足迹",businessType=BusinessType.DELETE)
    @DeleteMapping("/feiying/activity/{activityId}/footprints/{id}")
    public AjaxResult remove(@PathVariable Long activityId,@PathVariable Long id,@RequestParam int version) { footprints.remove(activityId,id,version,getUsername()); return success(); }
}
