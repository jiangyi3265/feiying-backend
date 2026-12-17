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
import com.ruoyi.feiying.domain.FyPromotionCustomer;
import com.ruoyi.feiying.service.IFyPromotionCustomerService;

/**
 * 推广客户佣金Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/promotion")
public class FyPromotionCustomerController extends BaseController
{
    @Autowired
    private IFyPromotionCustomerService fyPromotionCustomerService;

    /**
     * 查询推广客户佣金列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyPromotionCustomer fyPromotionCustomer)
    {
        startPage();
        List<FyPromotionCustomer> list = fyPromotionCustomerService.selectFyPromotionCustomerList(fyPromotionCustomer);
        return getDataTable(list);
    }

    /**
     * 导出推广客户佣金列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:export')")
    @Log(title = "推广客户佣金", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyPromotionCustomer fyPromotionCustomer)
    {
        List<FyPromotionCustomer> list = fyPromotionCustomerService.selectFyPromotionCustomerList(fyPromotionCustomer);
        ExcelUtil<FyPromotionCustomer> util = new ExcelUtil<FyPromotionCustomer>(FyPromotionCustomer.class);
        util.exportExcel(response, list, "推广客户佣金数据");
    }

    /**
     * 获取推广客户佣金详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:query')")
    @GetMapping(value = "/{customerId}")
    public AjaxResult getInfo(@PathVariable("customerId") Long customerId)
    {
        return success(fyPromotionCustomerService.selectFyPromotionCustomerByCustomerId(customerId));
    }

    /**
     * 新增推广客户佣金
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:add')")
    @Log(title = "推广客户佣金", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyPromotionCustomer fyPromotionCustomer)
    {
        return toAjax(fyPromotionCustomerService.insertFyPromotionCustomer(fyPromotionCustomer));
    }

    /**
     * 修改推广客户佣金
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:edit')")
    @Log(title = "推广客户佣金", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyPromotionCustomer fyPromotionCustomer)
    {
        return toAjax(fyPromotionCustomerService.updateFyPromotionCustomer(fyPromotionCustomer));
    }

    /**
     * 删除推广客户佣金
     */
    @PreAuthorize("@ss.hasPermi('feiying:promotion:remove')")
    @Log(title = "推广客户佣金", businessType = BusinessType.DELETE)
    @DeleteMapping("/{customerIds}")
    public AjaxResult remove(@PathVariable Long[] customerIds)
    {
        return toAjax(fyPromotionCustomerService.deleteFyPromotionCustomerByCustomerIds(customerIds));
    }
}
