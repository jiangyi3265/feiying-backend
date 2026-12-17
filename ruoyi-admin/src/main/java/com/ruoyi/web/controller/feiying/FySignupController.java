package com.ruoyi.web.controller.feiying;

import java.util.List;
import javax.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.service.IFySignupService;

/**
 * 活动报名Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/signup")
public class FySignupController extends BaseController
{
    @Autowired
    private IFySignupService fySignupService;
    @Autowired
    private com.ruoyi.feiying.service.SignupIdentityService signupIdentity;
    @Autowired
    private com.ruoyi.feiying.operations.SignupOverview signupOverview;

    @PreAuthorize("@ss.hasPermi('feiying:signup:list')")
    @GetMapping("/activities")
    public AjaxResult activities(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "") String activityName,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int pageNum,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "10") int pageSize)
    {
        return success(signupOverview.activities(activityName,pageNum,pageSize));
    }

    @PreAuthorize("@ss.hasPermi('feiying:signup:list')")
    @GetMapping("/trips/{tripId}/bookings")
    public AjaxResult tripBookings(@PathVariable long tripId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "") String search,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") int pageNum,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "10") int pageSize,
            HttpServletResponse response)
    {
        response.setHeader("Cache-Control", "no-store");
        return success(signupOverview.bookings(tripId,search,pageNum,pageSize));
    }

    @PreAuthorize("@ss.hasPermi('feiying:signup:identity')")
    @Log(title = "查看同行人保险资料", businessType = BusinessType.OTHER, isSaveRequestData = false, isSaveResponseData = false)
    @PostMapping("/{signupId}/insurance-identities")
    public AjaxResult insuranceIdentities(@PathVariable Long signupId, HttpServletResponse response)
    {
        response.setHeader("Cache-Control", "no-store");
        FySignup signup = fySignupService.selectFySignupBySignupId(signupId);
        if (signup == null) throw new com.ruoyi.common.exception.ServiceException("报名不存在");
        return success(signupIdentity.insuranceDetails(signup.getCompanions()));
    }

    /**
     * 查询活动报名列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:list')")
    @GetMapping("/list")
    public TableDataInfo list(FySignup fySignup)
    {
        startPage();
        List<FySignup> list = fySignupService.selectFySignupList(fySignup);
        return getDataTable(list);
    }

    /**
     * 导出活动报名列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:export')")
    @Log(title = "活动报名", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FySignup fySignup)
    {
        List<FySignup> list = fySignupService.selectFySignupList(fySignup);
        ExcelUtil<FySignup> util = new ExcelUtil<FySignup>(FySignup.class);
        util.exportExcel(response, list, "活动报名数据");
    }

    /**
     * 获取活动报名详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:query')")
    @GetMapping(value = "/{signupId}")
    public AjaxResult getInfo(@PathVariable("signupId") Long signupId)
    {
        return success(fySignupService.selectFySignupBySignupId(signupId));
    }

    /**
     * 新增活动报名
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:add')")
    @Log(title = "活动报名", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FySignup fySignup)
    {
        return toAjax(fySignupService.insertFySignup(fySignup));
    }

    /**
     * 修改活动报名
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:edit')")
    @Log(title = "活动报名", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FySignup fySignup)
    {
        return toAjax(fySignupService.updateFySignup(fySignup));
    }

    /**
     * 删除活动报名
     */
    @PreAuthorize("@ss.hasPermi('feiying:signup:remove')")
    @Log(title = "活动报名", businessType = BusinessType.DELETE)
    @DeleteMapping("/{signupIds}")
    public AjaxResult remove(@PathVariable Long[] signupIds)
    {
        return toAjax(fySignupService.deleteFySignupBySignupIds(signupIds));
    }
}
