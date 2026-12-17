package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FyVehicle;

/**
 * 车辆档案Mapper接口
 *
 * @author feiying
 */
public interface FyVehicleMapper
{
    /**
     * 查询车辆档案列表
     */
    public List<FyVehicle> selectFyVehicleList(FyVehicle fyVehicle);

    /**
     * 查询车辆档案
     */
    public FyVehicle selectFyVehicleByVehicleId(Long vehicleId);

    /**
     * 新增车辆档案
     */
    public int insertFyVehicle(FyVehicle fyVehicle);

    /**
     * 修改车辆档案
     */
    public int updateFyVehicle(FyVehicle fyVehicle);

    /**
     * 删除车辆档案
     */
    public int deleteFyVehicleByVehicleId(Long vehicleId);

    /**
     * 批量删除车辆档案
     */
    public int deleteFyVehicleByVehicleIds(Long[] vehicleIds);
}
