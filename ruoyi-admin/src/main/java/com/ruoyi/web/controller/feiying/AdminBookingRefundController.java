package com.ruoyi.web.controller.feiying;

import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.AdminBookingRefunds;

@RestController
@RequestMapping("/feiying/signup/trip-bookings/{id}/admin-refund")
public class AdminBookingRefundController extends BaseController {
    private final AdminBookingRefunds refunds;
    public AdminBookingRefundController(AdminBookingRefunds refunds){this.refunds=refunds;}
    @PreAuthorize("@ss.hasPermi('feiying:signup:list') and @ss.hasPermi('feiying:operations:manage')")
    @GetMapping
    public AjaxResult preview(@PathVariable long id,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");return success(refunds.preview(id));
    }
    @PreAuthorize("@ss.hasPermi('feiying:signup:list') and @ss.hasPermi('feiying:operations:manage')")
    @PostMapping
    public AjaxResult refund(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletResponse response){
        response.setHeader("Cache-Control","no-store");return success(refunds.refund(id,body,getUsername()));
    }
}
