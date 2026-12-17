package com.ruoyi.web.controller.feiying;

import com.fasterxml.jackson.databind.JsonNode;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.feiying.service.ActivityDraftService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/feiying/activity")
@PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit')")
public class ActivityDraftController extends BaseController {
    private final ActivityDraftService drafts;
    public ActivityDraftController(ActivityDraftService drafts) { this.drafts=drafts; }

    @GetMapping("/drafts")
    public AjaxResult list() { return success(drafts.list(getUserId())); }
    @GetMapping("/drafts/{id}")
    public AjaxResult get(@PathVariable String id) { return success(drafts.get(id,getUserId())); }
    @GetMapping("/drafts/{id}/compare")
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    public AjaxResult compare(@PathVariable String id,@RequestParam long version) { return success(drafts.compare(id,getUserId(),version)); }
    @PostMapping("/drafts/{id}/reconcile")
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="核对活动草稿",businessType=BusinessType.UPDATE,isSaveRequestData=false,isSaveResponseData=false)
    public AjaxResult reconcile(@PathVariable String id,@RequestBody JsonNode body) { return success(drafts.reconcile(id,getUserId(),body)); }
    @GetMapping("/editor/{id}")
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    public AjaxResult editor(@PathVariable long id) { return success(drafts.editor(id)); }

    @PutMapping("/drafts")
    public AjaxResult save(@RequestBody JsonNode body) {
        boolean existing=body.hasNonNull("activityId");
        if(!SecurityUtils.hasPermi(existing?"feiying:activity:edit":"feiying:activity:add")) throw new ServiceException("没有保存该活动草稿的权限");
        return success(drafts.save(body,getUserId()));
    }
    @DeleteMapping("/drafts/{id}")
    public AjaxResult delete(@PathVariable String id,@RequestParam long version) { drafts.delete(id,getUserId(),version); return success(); }
    @PostMapping("/drafts/{id}/publish")
    @Log(title="发布活动草稿",businessType=BusinessType.UPDATE, isSaveRequestData=false, isSaveResponseData=false)
    public AjaxResult publish(@PathVariable String id,@RequestBody JsonNode body) {
        return success(drafts.publish(id,getUserId(),ActivityDraftService.version(body),SecurityUtils.hasPermi("feiying:activity:add"),SecurityUtils.hasPermi("feiying:activity:edit"),SecurityUtils.hasPermi("feiying:operations:manage")));
    }
    @PostMapping("/drafts/{id}/publish-content")
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="发布活动图文",businessType=BusinessType.UPDATE,isSaveRequestData=false,isSaveResponseData=false)
    public AjaxResult publishContent(@PathVariable String id,@RequestBody JsonNode body) {
        return success(drafts.publishContent(id,getUserId(),ActivityDraftService.version(body)));
    }
    @PostMapping("/{id}/unpublish")
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title="下架活动",businessType=BusinessType.UPDATE)
    public AjaxResult unpublish(@PathVariable long id) { drafts.unpublish(id); return success(); }
}
