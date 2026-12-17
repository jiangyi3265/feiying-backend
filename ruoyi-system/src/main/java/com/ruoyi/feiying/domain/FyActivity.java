package com.ruoyi.feiying.domain;

import java.math.BigDecimal;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 越野活动对象 fy_activity
 *
 * @author feiying
 */
public class FyActivity extends BaseEntity
{
    /** 同次提交的团期报名配置，不存入活动表。 */
    private java.util.Map<String,Object> bookingTrip;
    public java.util.Map<String,Object> getBookingTrip() { return bookingTrip; }
    public void setBookingTrip(java.util.Map<String,Object> value) { bookingTrip = value; }
    private static final long serialVersionUID = 1L;

    /** 活动ID */
    @Excel(name = "活动ID")
    private Long activityId;

    /** 活动名称 */
    @Excel(name = "活动名称")
    private String title;

    /** 封面图 */
    @Excel(name = "封面图")
    private String image;

    /** 详情页补充图片，主封面始终作为第一张。null 表示更新时保留原值。 */
    private java.util.List<String> galleryImages;
    public java.util.List<String> getGalleryImages() { return galleryImages; }
    public void setGalleryImages(java.util.List<String> galleryImages) { this.galleryImages = galleryImages; }

    /** 独立视频，封面图仍用于列表。 */
    private String video;
    public String getVideo() { return video; }
    public void setVideo(String video) { this.video = video; }

    /** 活动分类 */
    @Excel(name = "活动分类")
    private String category;

    /** 团期 */
    @Excel(name = "团期")
    private String dateText;

    /** 可提前发布的多期团期预告；null 表示更新时保留，空串表示清空。 */
    private String scheduleText;
    public String getScheduleText() { return scheduleText; }
    public void setScheduleText(String scheduleText) { this.scheduleText = scheduleText; }

    /** 行程天数 */
    @Excel(name = "行程天数")
    private String durationText;

    /** 目的地 */
    @Excel(name = "目的地")
    private String location;

    /** 集合地点 */
    @Excel(name = "集合地点")
    private String gatherPlace;

    /** 行程结束地点，独立于集合地点，旧活动为空。 */
    @Excel(name = "结束地点")
    private String endPlace;

    public String getEndPlace() { return endPlace; }
    public void setEndPlace(String endPlace) { this.endPlace = endPlace; }

    /** 途经点，按顺序逗号分隔；集合地点与结束地点之间经过的地方，旧活动为空。 */
    @Excel(name = "途经点")
    private String waypoints;

    public String getWaypoints() { return waypoints; }
    public void setWaypoints(String waypoints) { this.waypoints = waypoints; }

    /**
     * 途经点列表，供客户端按顺序渲染，不落库。
     *
     * 必须标成只读：Jackson 默认把"只有 getter 的集合"当成可写属性，
     * 回传时会往这里 addAll。后台改活动是整对象读出再存回，
     * 一旦活动填了途经点，保存就会因为往不可变列表里塞数据而 400。
     */
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    public java.util.List<String> getWaypointList()
    {
        if (waypoints == null || waypoints.trim().isEmpty()) return java.util.Collections.emptyList();
        java.util.List<String> list = new java.util.ArrayList<>();
        // 运营可能用中英文逗号、顿号或换行分隔，都接受
        for (String item : waypoints.split("[,，、\\r\\n]+"))
        {
            String value = item.trim();
            if (!value.isEmpty() && !list.contains(value)) list.add(value);
        }
        return list;
    }

    /** 行程速览 */
    @Excel(name = "行程速览")
    private String routeText;

    /** 单人价格 */
    @Excel(name = "单人价格")
    private BigDecimal price;

    /** 评分 */
    @Excel(name = "评分")
    private BigDecimal rating;

    /** 评价数 */
    @Excel(name = "评价数")
    private Integer commentCount;

    /** 招募状态 */
    @Excel(name = "招募状态")
    private String recruitStatus;

    /** 已报名 */
    @Excel(name = "已报名")
    private Integer joined;

    /** 总名额 */
    @Excel(name = "总名额")
    private Integer capacity;

    /** 首页推荐 */
    @Excel(name = "首页推荐")
    private String isFeatured;

    /** 活动介绍 */
    @Excel(name = "活动介绍")
    private String intro;

    private java.util.List<ContentBlock> introBlocks;
    public java.util.List<ContentBlock> getIntroBlocks() { return introBlocks; }
    public void setIntroBlocks(java.util.List<ContentBlock> value) { this.introBlocks = value; }

    /** 活动报名须知。null 表示保留已有内容，空数组表示清空。 */
    private java.util.List<ContentBlock> vehicleRequirementsBlocks;
    public java.util.List<ContentBlock> getVehicleRequirementsBlocks() { return vehicleRequirementsBlocks; }
    public void setVehicleRequirementsBlocks(java.util.List<ContentBlock> value) { this.vehicleRequirementsBlocks = value; }

    private java.util.List<ContentBlock> logisticsServicesBlocks;
    public java.util.List<ContentBlock> getLogisticsServicesBlocks() { return logisticsServicesBlocks; }
    public void setLogisticsServicesBlocks(java.util.List<ContentBlock> value) { this.logisticsServicesBlocks = value; }

    private java.util.List<ContentBlock> feeIncludesBlocks;
    public java.util.List<ContentBlock> getFeeIncludesBlocks() { return feeIncludesBlocks; }
    public void setFeeIncludesBlocks(java.util.List<ContentBlock> value) { this.feeIncludesBlocks = value; }

    private java.util.List<ContentBlock> feeExcludesBlocks;
    public java.util.List<ContentBlock> getFeeExcludesBlocks() { return feeExcludesBlocks; }
    public void setFeeExcludesBlocks(java.util.List<ContentBlock> value) { this.feeExcludesBlocks = value; }

    /** Optional published official-account article. */
    private String officialArticleUrl;

    /** Optional uploaded QR image for the route book. */
    private String guideQrImage;
    public String getGuideQrImage() { return guideQrImage; }
    public void setGuideQrImage(String guideQrImage) { this.guideQrImage = guideQrImage; }

    public String getOfficialArticleUrl() { return officialArticleUrl; }
    public void setOfficialArticleUrl(String officialArticleUrl) { this.officialArticleUrl = officialArticleUrl; }

    /** 风险提示 */
    @Excel(name = "风险提示")
    private String riskNotice;

    /** 显示顺序 */
    @Excel(name = "显示顺序")
    private Integer orderNum;

    /** 状态 */
    @Excel(name = "状态")
    private String status;

    public void setActivityId(Long activityId)
    {
        this.activityId = activityId;
    }

    public Long getActivityId()
    {
        return activityId;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getTitle()
    {
        return title;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
    }

    public void setCategory(String category)
    {
        this.category = category;
    }

    public String getCategory()
    {
        return category;
    }

    public void setDateText(String dateText)
    {
        this.dateText = dateText;
    }

    public String getDateText()
    {
        return dateText;
    }

    public void setDurationText(String durationText)
    {
        this.durationText = durationText;
    }

    public String getDurationText()
    {
        return durationText;
    }

    public void setLocation(String location)
    {
        this.location = location;
    }

    public String getLocation()
    {
        return location;
    }

    public void setGatherPlace(String gatherPlace)
    {
        this.gatherPlace = gatherPlace;
    }

    public String getGatherPlace()
    {
        return gatherPlace;
    }

    public void setRouteText(String routeText)
    {
        this.routeText = routeText;
    }

    public String getRouteText()
    {
        return routeText;
    }

    public void setPrice(BigDecimal price)
    {
        this.price = price;
    }

    public BigDecimal getPrice()
    {
        return price;
    }

    public void setRating(BigDecimal rating)
    {
        this.rating = rating;
    }

    public BigDecimal getRating()
    {
        return rating;
    }

    public void setCommentCount(Integer commentCount)
    {
        this.commentCount = commentCount;
    }

    public Integer getCommentCount()
    {
        return commentCount;
    }

    public void setRecruitStatus(String recruitStatus)
    {
        this.recruitStatus = recruitStatus;
    }

    public String getRecruitStatus()
    {
        return recruitStatus;
    }

    public void setJoined(Integer joined)
    {
        this.joined = joined;
    }

    public Integer getJoined()
    {
        return joined;
    }

    public void setCapacity(Integer capacity)
    {
        this.capacity = capacity;
    }

    public Integer getCapacity()
    {
        return capacity;
    }

    public void setIsFeatured(String isFeatured)
    {
        this.isFeatured = isFeatured;
    }

    public String getIsFeatured()
    {
        return isFeatured;
    }

    public void setIntro(String intro)
    {
        this.intro = intro;
    }

    public String getIntro()
    {
        return intro;
    }

    public void setRiskNotice(String riskNotice)
    {
        this.riskNotice = riskNotice;
    }

    public String getRiskNotice()
    {
        return riskNotice;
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
            .append("activityId", getActivityId())
            .append("title", getTitle())
            .append("image", getImage())
            .append("category", getCategory())
            .append("dateText", getDateText())
            .append("durationText", getDurationText())
            .append("location", getLocation())
            .append("gatherPlace", getGatherPlace())
            .append("routeText", getRouteText())
            .append("price", getPrice())
            .append("rating", getRating())
            .append("commentCount", getCommentCount())
            .append("recruitStatus", getRecruitStatus())
            .append("joined", getJoined())
            .append("capacity", getCapacity())
            .append("isFeatured", getIsFeatured())
            .append("intro", getIntro())
            .append("riskNotice", getRiskNotice())
            .append("orderNum", getOrderNum())
            .append("status", getStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
