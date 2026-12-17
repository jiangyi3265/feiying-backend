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
import com.ruoyi.feiying.domain.FyProduct;
import com.ruoyi.feiying.service.IFyProductService;

/**
 * 越野装备商品Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/product")
public class FyProductController extends BaseController
{
    @Autowired
    private IFyProductService fyProductService;

    /**
     * 查询越野装备商品列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyProduct fyProduct)
    {
        startPage();
        List<FyProduct> list = fyProductService.selectFyProductList(fyProduct);
        return getDataTable(list);
    }

    /**
     * 导出越野装备商品列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:export')")
    @Log(title = "越野装备商品", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyProduct fyProduct)
    {
        List<FyProduct> list = fyProductService.selectFyProductList(fyProduct);
        ExcelUtil<FyProduct> util = new ExcelUtil<FyProduct>(FyProduct.class);
        util.exportExcel(response, list, "越野装备商品数据");
    }

    /**
     * 获取越野装备商品详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:query')")
    @GetMapping(value = "/{productId}")
    public AjaxResult getInfo(@PathVariable("productId") Long productId)
    {
        return success(fyProductService.selectFyProductByProductId(productId));
    }

    /**
     * 新增越野装备商品
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:add')")
    @Log(title = "越野装备商品", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyProduct fyProduct)
    {
        return toAjax(fyProductService.insertFyProduct(fyProduct));
    }

    /**
     * 修改越野装备商品
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:edit')")
    @Log(title = "越野装备商品", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyProduct fyProduct)
    {
        return toAjax(fyProductService.updateFyProduct(fyProduct));
    }

    /**
     * 删除越野装备商品
     */
    @PreAuthorize("@ss.hasPermi('feiying:product:remove')")
    @Log(title = "越野装备商品", businessType = BusinessType.DELETE)
    @DeleteMapping("/{productIds}")
    public AjaxResult remove(@PathVariable Long[] productIds)
    {
        return toAjax(fyProductService.deleteFyProductByProductIds(productIds));
    }
}
