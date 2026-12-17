package com.ruoyi.feiying.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 活动保障对象 fy_activity_guarantee
 *
 * @author feiying
 */
public class FyActivityGuarantee extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 保障ID */
    @Excel(name = "保障ID")
    private Long guaranteeId;

    /** 活动ID */
    @Excel(name = "活动ID")
    private Long activityId;

    /** 图标字符 */
    @Excel(name = "图标字符")
    private String icon;

    /** 保障名称 */
    @Excel(name = "保障名称")
    private String title;

    /** 简述 */
    @Excel(name = "简述")
    private String description;

    /** 详细说明 */
    @Excel(name = "详细说明")
    private String fullDescription;

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    public void setGuaranteeId(Long guaranteeId)
    {
        this.guaranteeId = guaranteeId;
    }

    public Long getGuaranteeId()
    {
        return guaranteeId;
    }

    public void setActivityId(Long activityId)
    {
        this.activityId = activityId;
    }

    public Long getActivityId()
    {
        return activityId;
    }

    public void setIcon(String icon)
    {
        this.icon = icon;
    }

    public String getIcon()
    {
        return icon;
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

    public void setFullDescription(String fullDescription)
    {
        this.fullDescription = fullDescription;
    }

    public String getFullDescription()
    {
        return fullDescription;
    }

    public void setOrderNum(Integer orderNum)
    {
        this.orderNum = orderNum;
    }

    public Integer getOrderNum()
    {
        return orderNum;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("guaranteeId", getGuaranteeId())
            .append("activityId", getActivityId())
            .append("icon", getIcon())
            .append("title", getTitle())
            .append("description", getDescription())
            .append("fullDescription", getFullDescription())
            .append("orderNum", getOrderNum())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .toString();
    }
}
