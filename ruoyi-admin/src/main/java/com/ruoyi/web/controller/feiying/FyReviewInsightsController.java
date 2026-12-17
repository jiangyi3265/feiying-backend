package com.ruoyi.web.controller.feiying;

import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.ReviewInsights;

@RestController
public class FyReviewInsightsController {
    private final ReviewInsights service;
    public FyReviewInsightsController(ReviewInsights service){this.service=service;}
    @PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
    @GetMapping("/feiying/operations/review-insights")
    public AjaxResult get(@RequestParam(defaultValue="0") long activityId,@RequestParam(defaultValue="0") long leaderId,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");return AjaxResult.success(service.admin(activityId,leaderId));
    }
}
