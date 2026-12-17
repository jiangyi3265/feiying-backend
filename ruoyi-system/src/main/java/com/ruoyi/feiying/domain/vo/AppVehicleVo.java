package com.ruoyi.feiying.domain.vo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.feiying.domain.FyVehicle;

/**
 * 用户端车辆视图对象
 *
 * 车牌在用户端只展示脱敏结果，改装配置拆成数组直接渲染标签。
 *
 * @author feiying
 */
public class AppVehicleVo extends FyVehicle
{
    private static final long serialVersionUID = 1L;

    /** 脱敏车牌 */
    private String plateMask;

    /** 改装配置数组 */
    private List<String> configList = new ArrayList<>();

    public static AppVehicleVo from(FyVehicle vehicle)
    {
        AppVehicleVo vo = new AppVehicleVo();
        vo.setVehicleId(vehicle.getVehicleId());
        vo.setMemberId(vehicle.getMemberId());
        vo.setName(vehicle.getName());
        vo.setModel(vehicle.getModel());
        vo.setPlate(vehicle.getPlate());
        vo.setPurchaseDate(vehicle.getPurchaseDate());
        vo.setConfigs(vehicle.getConfigs());
        vo.setImage(vehicle.getImage());
        vo.setCompletion(vehicle.getCompletion());
        vo.setIsDefault(vehicle.getIsDefault());
        vo.setPlateMask(maskPlate(vehicle.getPlate()));
        vo.setConfigList(splitConfigs(vehicle.getConfigs()));
        return vo;
    }

    /** 川A·F8888 → 川A · F8*** */
    private static String maskPlate(String plate)
    {
        if (StringUtils.isEmpty(plate))
        {
            return "";
        }
        String normalized = plate.replace("·", " · ").replaceAll("\\s+", " ").trim();
        int keep = normalized.length() - 3;
        if (keep <= 0)
        {
            return normalized;
        }
        return normalized.substring(0, keep) + "***";
    }

    private static List<String> splitConfigs(String configs)
    {
        if (StringUtils.isEmpty(configs))
        {
            return new ArrayList<>();
        }
        return Arrays.stream(configs.split(",")).map(String::trim).filter(StringUtils::isNotEmpty)
                .collect(Collectors.toList());
    }

    public String getPlateMask()
    {
        return plateMask;
    }

    public void setPlateMask(String plateMask)
    {
        this.plateMask = plateMask;
    }

    public List<String> getConfigList()
    {
        return configList;
    }

    public void setConfigList(List<String> configList)
    {
        this.configList = configList;
    }
}
