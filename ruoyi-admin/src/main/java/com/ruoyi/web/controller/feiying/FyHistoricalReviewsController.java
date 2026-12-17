package com.ruoyi.web.controller.feiying;

import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.HistoricalReviews;

@RestController
@RequestMapping("/feiying/operations/historical-reviews")
@PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
public class FyHistoricalReviewsController extends BaseController {
    private final HistoricalReviews reviews;
    public FyHistoricalReviewsController(HistoricalReviews reviews) { this.reviews=reviews; }
    @GetMapping("/list") public AjaxResult list(HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return success(reviews.list());
    }
    @PostMapping("/save") public AjaxResult save(@RequestBody Map<String,Object> body) { return success(reviews.save(body,getUsername())); }
    @PostMapping("/{id}/action") public AjaxResult action(@PathVariable long id,@RequestBody Map<String,Object> body) {
        reviews.action(id,body,getUsername()); return success();
    }
}
