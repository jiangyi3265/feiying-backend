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
import com.ruoyi.feiying.domain.FyProductCategory;
import com.ruoyi.feiying.service.IFyProductCategoryService;

/**
 * 商品分类Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/productCategory")
public class FyProductCategoryController extends BaseController
{
    @Autowired
    private IFyProductCategoryService fyProductCategoryService;

    /**
     * 查询商品分类列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyProductCategory fyProductCategory)
    {
        startPage();
        List<FyProductCategory> list = fyProductCategoryService.selectFyProductCategoryList(fyProductCategory);
        return getDataTable(list);
    }

    /**
     * 导出商品分类列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:export')")
    @Log(title = "商品分类", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyProductCategory fyProductCategory)
    {
        List<FyProductCategory> list = fyProductCategoryService.selectFyProductCategoryList(fyProductCategory);
        ExcelUtil<FyProductCategory> util = new ExcelUtil<FyProductCategory>(FyProductCategory.class);
        util.exportExcel(response, list, "商品分类数据");
    }

    /**
     * 获取商品分类详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:query')")
    @GetMapping(value = "/{categoryId}")
    public AjaxResult getInfo(@PathVariable("categoryId") Long categoryId)
    {
        return success(fyProductCategoryService.selectFyProductCategoryByCategoryId(categoryId));
    }

    /**
     * 新增商品分类
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:add')")
    @Log(title = "商品分类", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyProductCategory fyProductCategory)
    {
        return toAjax(fyProductCategoryService.insertFyProductCategory(fyProductCategory));
    }

    /**
     * 修改商品分类
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:edit')")
    @Log(title = "商品分类", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyProductCategory fyProductCategory)
    {
        return toAjax(fyProductCategoryService.updateFyProductCategory(fyProductCategory));
    }

    /**
     * 删除商品分类
     */
    @PreAuthorize("@ss.hasPermi('feiying:productCategory:remove')")
    @Log(title = "商品分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{categoryIds}")
    public AjaxResult remove(@PathVariable Long[] categoryIds)
    {
        return toAjax(fyProductCategoryService.deleteFyProductCategoryByCategoryIds(categoryIds));
    }
}
