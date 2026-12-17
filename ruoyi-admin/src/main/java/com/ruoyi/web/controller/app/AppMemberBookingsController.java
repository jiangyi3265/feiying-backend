package com.ruoyi.web.controller.app;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.MemberBookings;
import com.ruoyi.feiying.service.AppTokenService;

@Anonymous @RestController @RequestMapping("/app/operations")
public class AppMemberBookingsController {
    private final MemberBookings bookings;private final AppTokenService tokens;
    public AppMemberBookingsController(MemberBookings bookings,AppTokenService tokens){this.bookings=bookings;this.tokens=tokens;}
    @GetMapping("/my-bookings") public AjaxResult list(@RequestParam(defaultValue="全部") String status){return AjaxResult.success(bookings.list(tokens.currentMemberId(),status));}
}
