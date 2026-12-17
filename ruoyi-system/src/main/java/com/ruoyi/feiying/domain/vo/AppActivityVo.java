package com.ruoyi.feiying.domain.vo;

import com.ruoyi.feiying.domain.FyActivity;

/**
 * 用户端活动视图对象
 *
 * 在活动实体基础上补充剩余名额与当前会员是否收藏，避免用户端再做二次计算。
 *
 * @author feiying
 */
public class AppActivityVo extends FyActivity
{
    private static final long serialVersionUID = 1L;

    private Long favoriteCount = 0L;
    public Long getFavoriteCount() { return favoriteCount; }
    public void setFavoriteCount(Long value) { favoriteCount = value; }
    private Long completedPeople = 0L;
    private Long recentPaidPeople = 0L;
    private Boolean bookable = Boolean.FALSE;
    public Long getCompletedPeople() { return completedPeople; }
    public void setCompletedPeople(Long value) { completedPeople = value; }
    public Long getRecentPaidPeople() { return recentPaidPeople; }
    public void setRecentPaidPeople(Long value) { recentPaidPeople = value; }
    public Boolean getBookable() { return bookable; }
    public void setBookable(Boolean value) { bookable = value; }

    /** 剩余名额 */
    private Integer remaining;

    /** 当前会员是否已收藏 */
    private Boolean favorite = Boolean.FALSE;

    /** 默认团期集合点纬度，用于活动详情导航 */
    private Double gatherLat;

    /** 默认团期集合点经度，用于活动详情导航 */
    private Double gatherLng;

    /** 与默认集合点坐标对应的详细地址 */
    private String gatherAddress;

    public String getGatherAddress() { return gatherAddress; }
    public void setGatherAddress(String gatherAddress) { this.gatherAddress = gatherAddress; }

    public static AppActivityVo from(FyActivity activity, boolean favorite)
    {
        AppActivityVo vo = new AppActivityVo();
        vo.setActivityId(activity.getActivityId());
        vo.setTitle(activity.getTitle());
        vo.setImage(activity.getImage());
        vo.setGalleryImages(activity.getGalleryImages());
        vo.setVideo(activity.getVideo());
        vo.setCategory(activity.getCategory());
        vo.setDateText(activity.getDateText());
        vo.setScheduleText(activity.getScheduleText());
        vo.setDurationText(activity.getDurationText());
        vo.setLocation(activity.getLocation());
        vo.setGatherPlace(activity.getGatherPlace());
        vo.setEndPlace(activity.getEndPlace());
        vo.setWaypoints(activity.getWaypoints());
        vo.setRouteText(activity.getRouteText());
        vo.setPrice(activity.getPrice());
        vo.setRating(null);
        vo.setCommentCount(0);
        vo.setRecruitStatus(activity.getRecruitStatus());
        vo.setJoined(activity.getJoined());
        vo.setCapacity(activity.getCapacity());
        vo.setIsFeatured(activity.getIsFeatured());
        vo.setIntro(activity.getIntro());
        vo.setIntroBlocks(activity.getIntroBlocks());
        vo.setVehicleRequirementsBlocks(activity.getVehicleRequirementsBlocks());
        vo.setLogisticsServicesBlocks(activity.getLogisticsServicesBlocks());
        vo.setFeeIncludesBlocks(activity.getFeeIncludesBlocks());
        vo.setFeeExcludesBlocks(activity.getFeeExcludesBlocks());

        vo.setOfficialArticleUrl(activity.getOfficialArticleUrl());
        vo.setGuideQrImage(activity.getGuideQrImage());
        vo.setRiskNotice(activity.getRiskNotice());
        vo.setOrderNum(activity.getOrderNum());
        vo.setStatus(activity.getStatus());
        int capacity = activity.getCapacity() == null ? 0 : activity.getCapacity();
        int joined = activity.getJoined() == null ? 0 : activity.getJoined();
        vo.setRemaining(Math.max(capacity - joined, 0));
        vo.setFavorite(favorite);
        return vo;
    }

    public Integer getRemaining()
    {
        return remaining;
    }

    public void setRemaining(Integer remaining)
    {
        this.remaining = remaining;
    }

    public Boolean getFavorite()
    {
        return favorite;
    }

    public void setFavorite(Boolean favorite)
    {
        this.favorite = favorite;
    }

    public Double getGatherLat()
    {
        return gatherLat;
    }

    public void setGatherLat(Double gatherLat)
    {
        this.gatherLat = gatherLat;
    }

    public Double getGatherLng()
    {
        return gatherLng;
    }

    public void setGatherLng(Double gatherLng)
    {
        this.gatherLng = gatherLng;
    }
}
