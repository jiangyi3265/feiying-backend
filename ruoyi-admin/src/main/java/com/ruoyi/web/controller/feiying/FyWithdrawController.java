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
import com.ruoyi.feiying.domain.FyWithdraw;
import com.ruoyi.feiying.service.IFyWithdrawService;

/**
 * 提现申请Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/withdraw")
public class FyWithdrawController extends BaseController
{
    @Autowired
    private IFyWithdrawService fyWithdrawService;

    /**
     * 查询提现申请列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyWithdraw fyWithdraw)
    {
        startPage();
        List<FyWithdraw> list = fyWithdrawService.selectFyWithdrawList(fyWithdraw);
        return getDataTable(list);
    }

    /**
     * 导出提现申请列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:export')")
    @Log(title = "提现申请", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyWithdraw fyWithdraw)
    {
        List<FyWithdraw> list = fyWithdrawService.selectFyWithdrawList(fyWithdraw);
        ExcelUtil<FyWithdraw> util = new ExcelUtil<FyWithdraw>(FyWithdraw.class);
        util.exportExcel(response, list, "提现申请数据");
    }

    /**
     * 获取提现申请详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:query')")
    @GetMapping(value = "/{withdrawId}")
    public AjaxResult getInfo(@PathVariable("withdrawId") Long withdrawId)
    {
        return success(fyWithdrawService.selectFyWithdrawByWithdrawId(withdrawId));
    }

    /**
     * 新增提现申请
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:add')")
    @Log(title = "提现申请", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyWithdraw fyWithdraw)
    {
        return toAjax(fyWithdrawService.insertFyWithdraw(fyWithdraw));
    }

    /**
     * 修改提现申请
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:edit')")
    @Log(title = "提现申请", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyWithdraw fyWithdraw)
    {
        return toAjax(fyWithdrawService.updateFyWithdraw(fyWithdraw));
    }

    /**
     * 删除提现申请
     */
    @PreAuthorize("@ss.hasPermi('feiying:withdraw:remove')")
    @Log(title = "提现申请", businessType = BusinessType.DELETE)
    @DeleteMapping("/{withdrawIds}")
    public AjaxResult remove(@PathVariable Long[] withdrawIds)
    {
        return toAjax(fyWithdrawService.deleteFyWithdrawByWithdrawIds(withdrawIds));
    }
}
