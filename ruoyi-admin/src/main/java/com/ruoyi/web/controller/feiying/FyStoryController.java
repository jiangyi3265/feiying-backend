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
import com.ruoyi.feiying.domain.FyStory;
import com.ruoyi.feiying.service.IFyStoryService;

/**
 * 种草内容Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/story")
public class FyStoryController extends BaseController
{
    @Autowired
    private IFyStoryService fyStoryService;

    /**
     * 查询种草内容列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyStory fyStory)
    {
        startPage();
        List<FyStory> list = fyStoryService.selectFyStoryList(fyStory);
        return getDataTable(list);
    }

    /**
     * 导出种草内容列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:export')")
    @Log(title = "种草内容", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyStory fyStory)
    {
        List<FyStory> list = fyStoryService.selectFyStoryList(fyStory);
        ExcelUtil<FyStory> util = new ExcelUtil<FyStory>(FyStory.class);
        util.exportExcel(response, list, "种草内容数据");
    }

    /**
     * 获取种草内容详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:query')")
    @GetMapping(value = "/{storyId}")
    public AjaxResult getInfo(@PathVariable("storyId") Long storyId)
    {
        return success(fyStoryService.selectFyStoryByStoryId(storyId));
    }

    /**
     * 新增种草内容
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:add')")
    @Log(title = "种草内容", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyStory fyStory)
    {
        return toAjax(fyStoryService.insertFyStory(fyStory));
    }

    /**
     * 修改种草内容
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:edit')")
    @Log(title = "种草内容", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyStory fyStory)
    {
        return toAjax(fyStoryService.updateFyStory(fyStory));
    }

    /**
     * 删除种草内容
     */
    @PreAuthorize("@ss.hasPermi('feiying:story:remove')")
    @Log(title = "种草内容", businessType = BusinessType.DELETE)
    @DeleteMapping("/{storyIds}")
    public AjaxResult remove(@PathVariable Long[] storyIds)
    {
        return toAjax(fyStoryService.deleteFyStoryByStoryIds(storyIds));
    }
}
