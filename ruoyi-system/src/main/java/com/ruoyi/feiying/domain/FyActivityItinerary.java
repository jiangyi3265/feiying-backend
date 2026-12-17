package com.ruoyi.feiying.domain;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 活动行程对象 fy_activity_itinerary
 *
 * @author feiying
 */
public class FyActivityItinerary extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 行程ID */
    @Excel(name = "行程ID")
    private Long itineraryId;

    /** 活动ID */
    @Excel(name = "活动ID")
    private Long activityId;

    /** 日期标记 */
    @Excel(name = "日期标记")
    private String dayLabel;

    /** 行程标题 */
    @Excel(name = "行程标题")
    private String title;

    /** 行程说明 */
    @Excel(name = "行程说明")
    private String description;

    private java.util.List<ContentBlock> descriptionBlocks;
    public java.util.List<ContentBlock> getDescriptionBlocks() { return descriptionBlocks; }
    public void setDescriptionBlocks(java.util.List<ContentBlock> value) { this.descriptionBlocks = value; }

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    public void setItineraryId(Long itineraryId)
    {
        this.itineraryId = itineraryId;
    }

    public Long getItineraryId()
    {
        return itineraryId;
    }

    public void setActivityId(Long activityId)
    {
        this.activityId = activityId;
    }

    public Long getActivityId()
    {
        return activityId;
    }

    public void setDayLabel(String dayLabel)
    {
        this.dayLabel = dayLabel;
    }

    public String getDayLabel()
    {
        return dayLabel;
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
            .append("itineraryId", getItineraryId())
            .append("activityId", getActivityId())
            .append("dayLabel", getDayLabel())
            .append("title", getTitle())
            .append("description", getDescription())
            .append("orderNum", getOrderNum())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .toString();
    }
}
