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
import com.ruoyi.feiying.domain.FyVehicleRecommend;
import com.ruoyi.feiying.service.IFyVehicleRecommendService;

/**
 * 改装推荐Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/recommend")
public class FyVehicleRecommendController extends BaseController
{
    @Autowired
    private IFyVehicleRecommendService fyVehicleRecommendService;

    /**
     * 查询改装推荐列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyVehicleRecommend fyVehicleRecommend)
    {
        startPage();
        List<FyVehicleRecommend> list = fyVehicleRecommendService.selectFyVehicleRecommendList(fyVehicleRecommend);
        return getDataTable(list);
    }

    /**
     * 导出改装推荐列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:export')")
    @Log(title = "改装推荐", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyVehicleRecommend fyVehicleRecommend)
    {
        List<FyVehicleRecommend> list = fyVehicleRecommendService.selectFyVehicleRecommendList(fyVehicleRecommend);
        ExcelUtil<FyVehicleRecommend> util = new ExcelUtil<FyVehicleRecommend>(FyVehicleRecommend.class);
        util.exportExcel(response, list, "改装推荐数据");
    }

    /**
     * 获取改装推荐详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:query')")
    @GetMapping(value = "/{recommendId}")
    public AjaxResult getInfo(@PathVariable("recommendId") Long recommendId)
    {
        return success(fyVehicleRecommendService.selectFyVehicleRecommendByRecommendId(recommendId));
    }

    /**
     * 新增改装推荐
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:add')")
    @Log(title = "改装推荐", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyVehicleRecommend fyVehicleRecommend)
    {
        return toAjax(fyVehicleRecommendService.insertFyVehicleRecommend(fyVehicleRecommend));
    }

    /**
     * 修改改装推荐
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:edit')")
    @Log(title = "改装推荐", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyVehicleRecommend fyVehicleRecommend)
    {
        return toAjax(fyVehicleRecommendService.updateFyVehicleRecommend(fyVehicleRecommend));
    }

    /**
     * 删除改装推荐
     */
    @PreAuthorize("@ss.hasPermi('feiying:recommend:remove')")
    @Log(title = "改装推荐", businessType = BusinessType.DELETE)
    @DeleteMapping("/{recommendIds}")
    public AjaxResult remove(@PathVariable Long[] recommendIds)
    {
        return toAjax(fyVehicleRecommendService.deleteFyVehicleRecommendByRecommendIds(recommendIds));
    }
}
