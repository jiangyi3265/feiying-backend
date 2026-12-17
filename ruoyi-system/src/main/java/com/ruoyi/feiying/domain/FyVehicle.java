package com.ruoyi.feiying.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 车辆档案对象 fy_vehicle
 *
 * @author feiying
 */
public class FyVehicle extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 车辆ID */
    @Excel(name = "车辆ID")
    private Long vehicleId;

    /** 会员ID */
    @Excel(name = "会员ID")
    private Long memberId;

    /** 车辆昵称 */
    @Excel(name = "车辆昵称")
    private String name;

    /** 车型 */
    @Excel(name = "车型")
    private String model;

    /** 车牌号 */
    @Excel(name = "车牌号")
    private String plate;

    /** 购车时间 */
    @Excel(name = "购车时间")
    private String purchaseDate;

    /** 改装配置 */
    @Excel(name = "改装配置")
    private String configs;

    /** 新版表单必答校验标记，不作为业务数据库列保存。 */
    private Integer equipmentVersion;
    public Integer getEquipmentVersion() { return equipmentVersion; }
    public void setEquipmentVersion(Integer equipmentVersion) { this.equipmentVersion = equipmentVersion; }

    /** 车辆照片 */
    @Excel(name = "车辆照片")
    private String image;

    /** 档案完整度 */
    @Excel(name = "档案完整度")
    private Integer completion;

    /** 默认车辆 */
    @Excel(name = "默认车辆")
    private String isDefault;

    public void setVehicleId(Long vehicleId)
    {
        this.vehicleId = vehicleId;
    }

    public Long getVehicleId()
    {
        return vehicleId;
    }

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getName()
    {
        return name;
    }

    public void setModel(String model)
    {
        this.model = model;
    }

    public String getModel()
    {
        return model;
    }

    public void setPlate(String plate)
    {
        this.plate = plate;
    }

    public String getPlate()
    {
        return plate;
    }

    public void setPurchaseDate(String purchaseDate)
    {
        this.purchaseDate = purchaseDate;
    }

    public String getPurchaseDate()
    {
        return purchaseDate;
    }

    public void setConfigs(String configs)
    {
        this.configs = configs;
    }

    public String getConfigs()
    {
        return configs;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
    }

    public void setCompletion(Integer completion)
    {
        this.completion = completion;
    }

    public Integer getCompletion()
    {
        return completion;
    }

    public void setIsDefault(String isDefault)
    {
        this.isDefault = isDefault;
    }

    public String getIsDefault()
    {
        return isDefault;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("vehicleId", getVehicleId())
            .append("memberId", getMemberId())
            .append("name", getName())
            .append("model", getModel())
            .append("plate", getPlate())
            .append("purchaseDate", getPurchaseDate())
            .append("configs", getConfigs())
            .append("image", getImage())
            .append("completion", getCompletion())
            .append("isDefault", getIsDefault())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
