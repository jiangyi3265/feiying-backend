package com.ruoyi.web.controller.app;

import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.ReviewInsights;

@Anonymous
@RestController
public class AppReviewInsightsController {
    private final ReviewInsights service;
    public AppReviewInsightsController(ReviewInsights service){this.service=service;}
    @GetMapping("/app/operations/review-insights")
    public AjaxResult get(@RequestParam long activityId,@RequestParam(defaultValue="0") long beforeId,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");return AjaxResult.success(service.published(activityId,beforeId));
    }
}
