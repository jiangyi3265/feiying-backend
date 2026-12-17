package com.ruoyi.feiying.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 改装推荐对象 fy_vehicle_recommend
 *
 * @author feiying
 */
public class FyVehicleRecommend extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    private String modelKeywords;
    public String getModelKeywords() { return modelKeywords; }
    public void setModelKeywords(String value) { modelKeywords=value; }
    private String requiredConfigs;
    public String getRequiredConfigs() { return requiredConfigs; }
    public void setRequiredConfigs(String value) { requiredConfigs=value; }
    private String missingConfigs;
    public String getMissingConfigs() { return missingConfigs; }
    public void setMissingConfigs(String value) { missingConfigs=value; }

    /** 推荐ID */
    @Excel(name = "推荐ID")
    private Long recommendId;

    /** 推荐标题 */
    @Excel(name = "推荐标题")
    private String title;

    /** 推荐说明 */
    @Excel(name = "推荐说明")
    private String description;

    /** 配图 */
    @Excel(name = "配图")
    private String image;

    /** 优先级 */
    @Excel(name = "优先级")
    private String priority;

    /** 关联商品 */
    @Excel(name = "关联商品")
    private Long productId;

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    /** 状态 */
    @Excel(name = "状态")
    private String status;

    public void setRecommendId(Long recommendId)
    {
        this.recommendId = recommendId;
    }

    public Long getRecommendId()
    {
        return recommendId;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getTitle()
    {
        return title;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public String getDescription()
    {
        return description;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
    }

    public void setPriority(String priority)
    {
        this.priority = priority;
    }

    public String getPriority()
    {
        return priority;
    }

    public void setProductId(Long productId)
    {
        this.productId = productId;
    }

    public Long getProductId()
    {
        return productId;
    }

    public void setOrderNum(Integer orderNum)
    {
        this.orderNum = orderNum;
    }

    public Integer getOrderNum()
    {
        return orderNum;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getStatus()
    {
        return status;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("recommendId", getRecommendId())
            .append("title", getTitle())
            .append("description", getDescription())
            .append("image", getImage())
            .append("priority", getPriority())
            .append("productId", getProductId())
            .append("orderNum", getOrderNum())
            .append("status", getStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .toString();
    }
}
