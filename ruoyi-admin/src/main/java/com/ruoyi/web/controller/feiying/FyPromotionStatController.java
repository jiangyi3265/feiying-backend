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
import com.ruoyi.feiying.domain.FyPromotionStat;
import com.ruoyi.feiying.service.IFyPromotionStatService;

/**
 * 推广日统计Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/promotion/stat")
public class FyPromotionStatController extends BaseController
{
    @Autowired
    private IFyPromotionStatService fyPromotionStatService;

    /**
     * 查询推广日统计列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyPromotionStat fyPromotionStat)
    {
        startPage();
        List<FyPromotionStat> list = fyPromotionStatService.selectFyPromotionStatList(fyPromotionStat);
        return getDataTable(list);
    }

    /**
     * 导出推广日统计列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:export')")
    @Log(title = "推广日统计", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyPromotionStat fyPromotionStat)
    {
        List<FyPromotionStat> list = fyPromotionStatService.selectFyPromotionStatList(fyPromotionStat);
        ExcelUtil<FyPromotionStat> util = new ExcelUtil<FyPromotionStat>(FyPromotionStat.class);
        util.exportExcel(response, list, "推广日统计数据");
    }

    /**
     * 获取推广日统计详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:query')")
    @GetMapping(value = "/{statId}")
    public AjaxResult getInfo(@PathVariable("statId") Long statId)
    {
        return success(fyPromotionStatService.selectFyPromotionStatByStatId(statId));
    }

    /**
     * 新增推广日统计
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:add')")
    @Log(title = "推广日统计", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyPromotionStat fyPromotionStat)
    {
        return toAjax(fyPromotionStatService.insertFyPromotionStat(fyPromotionStat));
    }

    /**
     * 修改推广日统计
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:edit')")
    @Log(title = "推广日统计", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyPromotionStat fyPromotionStat)
    {
        return toAjax(fyPromotionStatService.updateFyPromotionStat(fyPromotionStat));
    }

    /**
     * 删除推广日统计
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:remove')")
    @Log(title = "推广日统计", businessType = BusinessType.DELETE)
    @DeleteMapping("/{statIds}")
    public AjaxResult remove(@PathVariable Long[] statIds)
    {
        return toAjax(fyPromotionStatService.deleteFyPromotionStatByStatIds(statIds));
    }
}
