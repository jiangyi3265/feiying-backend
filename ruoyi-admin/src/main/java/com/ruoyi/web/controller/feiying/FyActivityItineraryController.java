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
import com.ruoyi.feiying.domain.FyActivityItinerary;
import com.ruoyi.feiying.service.IFyActivityItineraryService;

/**
 * 活动行程Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/activity/itinerary")
public class FyActivityItineraryController extends BaseController
{
    @Autowired
    private IFyActivityItineraryService fyActivityItineraryService;

    /**
     * 查询活动行程列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyActivityItinerary fyActivityItinerary)
    {
        startPage();
        List<FyActivityItinerary> list = fyActivityItineraryService.selectFyActivityItineraryList(fyActivityItinerary);
        return getDataTable(list);
    }

    /**
     * 导出活动行程列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:export')")
    @Log(title = "活动行程", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyActivityItinerary fyActivityItinerary)
    {
        List<FyActivityItinerary> list = fyActivityItineraryService.selectFyActivityItineraryList(fyActivityItinerary);
        ExcelUtil<FyActivityItinerary> util = new ExcelUtil<FyActivityItinerary>(FyActivityItinerary.class);
        util.exportExcel(response, list, "活动行程数据");
    }

    /**
     * 获取活动行程详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:query')")
    @GetMapping(value = "/{itineraryId}")
    public AjaxResult getInfo(@PathVariable("itineraryId") Long itineraryId)
    {
        return success(fyActivityItineraryService.selectFyActivityItineraryByItineraryId(itineraryId));
    }

    /**
     * 新增活动行程
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:add')")
    @Log(title = "活动行程", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyActivityItinerary fyActivityItinerary)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 修改活动行程
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:edit')")
    @Log(title = "活动行程", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyActivityItinerary fyActivityItinerary)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }

    /**
     * 删除活动行程
     */
    @PreAuthorize("@ss.hasPermi('feiying:activity:remove')")
    @Log(title = "活动行程", businessType = BusinessType.DELETE)
    @DeleteMapping("/{itineraryIds}")
    public AjaxResult remove(@PathVariable Long[] itineraryIds)
    {
        return AjaxResult.error("编辑与发布已分开，请先复制当前编辑内容，再刷新后台，使用保存草稿或发布到小程序");
    }
}
