package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.Size;

/**
 * 用户端可自行维护的车辆字段白名单。
 *
 * 原先直接以 FyVehicle 接收请求体，会员可顺带写入 memberId、completion、delFlag
 * 等服务端自有字段；这里只放行真正属于用户填写的内容。
 *
 * @author feiying
 */
public class AppVehicleRequest
{
    /** 为空表示新增 */
    private Long vehicleId;

    @Size(max = 50, message = "车辆名称不能超过50个字符")
    private String name;

    @Size(max = 50, message = "车型不能超过50个字符")
    private String model;

    @Size(max = 30, message = "车牌号不能超过30个字符")
    private String plate;

    @Size(max = 30, message = "购车时间不能超过30个字符")
    private String purchaseDate;

    @Size(max = 255, message = "改装配置超出长度限制")
    private String configs;

    /** 新版表单必答校验标记，不作为业务数据库列保存。 */
    private Integer equipmentVersion;
    public Integer getEquipmentVersion() { return equipmentVersion; }
    public void setEquipmentVersion(Integer equipmentVersion) { this.equipmentVersion = equipmentVersion; }

    /** 车辆照片，仅接受 /app/upload/image 返回的路径或随包素材 */
    @Size(max = 255, message = "车辆照片地址过长")
    private String image;

    public Long getVehicleId()
    {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId)
    {
        this.vehicleId = vehicleId;
    }

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getModel()
    {
        return model;
    }

    public void setModel(String model)
    {
        this.model = model;
    }

    public String getPlate()
    {
        return plate;
    }

    public void setPlate(String plate)
    {
        this.plate = plate;
    }

    public String getPurchaseDate()
    {
        return purchaseDate;
    }

    public void setPurchaseDate(String purchaseDate)
    {
        this.purchaseDate = purchaseDate;
    }

    public String getConfigs()
    {
        return configs;
    }

    public void setConfigs(String configs)
    {
        this.configs = configs;
    }

    public String getImage()
    {
        return image;
    }

    public void setImage(String image)
    {
        this.image = image;
    }
}
