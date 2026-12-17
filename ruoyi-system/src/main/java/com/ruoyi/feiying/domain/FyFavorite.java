package com.ruoyi.feiying.domain;

import java.io.Serializable;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 收藏对象 fy_favorite
 *
 * @author feiying
 */
public class FyFavorite implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 收藏类型：活动 */
    public static final String TYPE_ACTIVITY = "activity";

    /** 收藏类型：种草内容 */
    public static final String TYPE_STORY = "story";

    /** 收藏ID */
    private Long favoriteId;

    /** 会员ID */
    private Long memberId;

    /** 收藏类型 */
    private String targetType;

    /** 目标ID */
    private Long targetId;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    public Long getFavoriteId()
    {
        return favoriteId;
    }

    public void setFavoriteId(Long favoriteId)
    {
        this.favoriteId = favoriteId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public String getTargetType()
    {
        return targetType;
    }

    public void setTargetType(String targetType)
    {
        this.targetType = targetType;
    }

    public Long getTargetId()
    {
        return targetId;
    }

    public void setTargetId(Long targetId)
    {
        this.targetId = targetId;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }
}
