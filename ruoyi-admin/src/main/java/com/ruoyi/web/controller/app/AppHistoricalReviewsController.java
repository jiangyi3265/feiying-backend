package com.ruoyi.web.controller.app;

import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.HistoricalReviews;

@Anonymous
@RestController
public class AppHistoricalReviewsController {
    private final HistoricalReviews reviews;
    public AppHistoricalReviewsController(HistoricalReviews reviews) { this.reviews=reviews; }
    @GetMapping("/app/operations/historical-reviews")
    public AjaxResult list(@RequestParam long activityId,HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return AjaxResult.success(reviews.published(activityId));
    }
}
