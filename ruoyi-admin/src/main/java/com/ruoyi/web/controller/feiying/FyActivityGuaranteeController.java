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
import com.ruoyi.feiying.domain.FyActivityGuarantee;
import com.ruoyi.feiying.service.IFyActivityGuaranteeService;

/**
 * 活动保障Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/activity/guarantee")
public class FyActivityGuaranteeController extends BaseController
{
    @Autowired
    private IFyActivityGuaranteeService fyActivityGuaranteeService;

    /**
     * 查询活动保障列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyActivityGuarantee fyActivityGuarantee)
    {
        startPage();
        List<FyActivityGuarantee> list = fyActivityGuaranteeService.selectFyActivityGuaranteeList(fyActivityGuarantee);
        return getDataTable(list);
    }

    /**
     * 导出活动保障列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:export')")
    @Log(title = "活动保障", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyActivityGuarantee fyActivityGuarantee)
    {
        List<FyActivityGuarantee> list = fyActivityGuaranteeService.selectFyActivityGuaranteeList(fyActivityGuarantee);
        ExcelUtil<FyActivityGuarantee> util = new ExcelUtil<FyActivityGuarantee>(FyActivityGuarantee.class);
        util.exportExcel(response, list, "活动保障数据");
    }

    /**
     * 获取活动保障详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:query')")
    @GetMapping(value = "/{guaranteeId}")
    public AjaxResult getInfo(@PathVariable("guaranteeId") Long guaranteeId)
    {
        return success(fyActivityGuaranteeService.selectFyActivityGuaranteeByGuaranteeId(guaranteeId));
    }

    /**
     * 新增活动保障
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:add')")
    @Log(title = "活动保障", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyActivityGuarantee fyActivityGuarantee)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 修改活动保障
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title = "活动保障", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyActivityGuarantee fyActivityGuarantee)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 删除活动保障
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:remove')")
    @Log(title = "活动保障", businessType = BusinessType.DELETE)
    @DeleteMapping("/{guaranteeIds}")
    public AjaxResult remove(@PathVariable Long[] guaranteeIds)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }
}
