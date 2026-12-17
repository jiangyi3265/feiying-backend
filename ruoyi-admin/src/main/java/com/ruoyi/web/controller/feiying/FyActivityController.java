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
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.service.IFyActivityService;

/**
 * 越野活动Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/activity")
public class FyActivityController extends BaseController
{
    @Autowired
    private IFyActivityService fyActivityService;

    /**
     * 查询越野活动列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyActivity fyActivity)
    {
        startPage();
        List<FyActivity> list = fyActivityService.selectFyActivityList(fyActivity);
        return getDataTable(list);
    }

    /**
     * 导出越野活动列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:export')")
    @Log(title = "越野活动", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyActivity fyActivity)
    {
        List<FyActivity> list = fyActivityService.selectFyActivityList(fyActivity);
        ExcelUtil<FyActivity> util = new ExcelUtil<FyActivity>(FyActivity.class);
        util.exportExcel(response, list, "越野活动数据");
    }

    /**
     * 获取越野活动详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:query')")
    @GetMapping(value = "/{activityId}")
    public AjaxResult getInfo(@PathVariable("activityId") Long activityId)
    {
        return success(fyActivityService.selectFyActivityByActivityId(activityId));
    }

    /**
     * 新增越野活动
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:add') && (#p0.bookingTrip == null || @ss.hasPermi('feiying:operations:manage'))")
    @Log(title = "越野活动", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyActivity fyActivity)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 修改越野活动
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit') && (#p0.bookingTrip == null || @ss.hasPermi('feiying:operations:manage'))")
    @Log(title = "越野活动", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyActivity fyActivity)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 删除越野活动
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:remove')")
    @Log(title = "越野活动", businessType = BusinessType.DELETE)
    @DeleteMapping("/{activityIds}")
    public AjaxResult remove(@PathVariable Long[] activityIds)
    {
        return toAjax(fyActivityService.deleteFyActivityByActivityIds(activityIds));
    }
}
