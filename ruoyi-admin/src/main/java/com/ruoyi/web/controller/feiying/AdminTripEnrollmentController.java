package com.ruoyi.web.controller.feiying;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.feiying.operations.AdminTripEnrollment;

@RestController
@RequestMapping("/feiying/operations/trips/{id}/enrollment")
public class AdminTripEnrollmentController extends BaseController {
    private final AdminTripEnrollment enrollment;
    public AdminTripEnrollmentController(AdminTripEnrollment enrollment){this.enrollment=enrollment;}
    @GetMapping @PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
    public AjaxResult preview(@PathVariable long id,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return success(enrollment.preview(id));}
    @PostMapping @PreAuthorize("@ss.hasPermi('feiying:operations:manage')")
    public AjaxResult update(@PathVariable long id,@RequestBody Map<String,Object> input,HttpServletResponse response){response.setHeader("Cache-Control","no-store");return success(enrollment.update(id,input,getUsername()));}
}
