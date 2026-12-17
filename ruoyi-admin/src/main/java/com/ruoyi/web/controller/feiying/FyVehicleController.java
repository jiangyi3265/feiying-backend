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
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.service.IFyVehicleService;

/**
 * 车辆档案Controller
 *
 * @author feiying
 */
@RestController
@RequestMapping("/feiying/vehicle")
public class FyVehicleController extends BaseController
{
    @Autowired
    private IFyVehicleService fyVehicleService;

    /**
     * 查询车辆档案列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:list')")
    @GetMapping("/list")
    public TableDataInfo list(FyVehicle fyVehicle)
    {
        startPage();
        List<FyVehicle> list = fyVehicleService.selectFyVehicleList(fyVehicle);
        return getDataTable(list);
    }

    /**
     * 导出车辆档案列表
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:export')")
    @Log(title = "车辆档案", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, FyVehicle fyVehicle)
    {
        List<FyVehicle> list = fyVehicleService.selectFyVehicleList(fyVehicle);
        ExcelUtil<FyVehicle> util = new ExcelUtil<FyVehicle>(FyVehicle.class);
        util.exportExcel(response, list, "车辆档案数据");
    }

    /**
     * 获取车辆档案详细信息
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:query')")
    @GetMapping(value = "/{vehicleId}")
    public AjaxResult getInfo(@PathVariable("vehicleId") Long vehicleId)
    {
        return success(fyVehicleService.selectFyVehicleByVehicleId(vehicleId));
    }

    /**
     * 新增车辆档案
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:add')")
    @Log(title = "车辆档案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody FyVehicle fyVehicle)
    {
        return toAjax(fyVehicleService.insertFyVehicle(fyVehicle));
    }

    /**
     * 修改车辆档案
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:edit')")
    @Log(title = "车辆档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody FyVehicle fyVehicle)
    {
        return toAjax(fyVehicleService.updateFyVehicle(fyVehicle));
    }

    /**
     * 删除车辆档案
     */
    @PreAuthorize("@ss.hasPermi('feiying:vehicle:remove')")
    @Log(title = "车辆档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{vehicleIds}")
    public AjaxResult remove(@PathVariable Long[] vehicleIds)
    {
        return toAjax(fyVehicleService.deleteFyVehicleByVehicleIds(vehicleIds));
    }
}
