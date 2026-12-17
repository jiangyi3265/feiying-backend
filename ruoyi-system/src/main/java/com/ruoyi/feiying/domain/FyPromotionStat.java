package com.ruoyi.feiying.domain;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 推广日统计对象 fy_promotion_stat
 *
 * @author feiying
 */
public class FyPromotionStat extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 统计ID */
    @Excel(name = "统计ID")
    private Long statId;

    /** 会员ID */
    @Excel(name = "会员ID")
    private Long memberId;

    /** 统计日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "统计日期", width = 30, dateFormat = "yyyy-MM-dd")
    private Date statDate;

    /** 分享次数 */
    @Excel(name = "分享次数")
    private Integer shareCount;

    /** 点击次数 */
    @Excel(name = "点击次数")
    private Integer clickCount;

    /** 报名次数 */
    @Excel(name = "报名次数")
    private Integer signupCount;

    public void setStatId(Long statId)
    {
        this.statId = statId;
    }

    public Long getStatId()
    {
        return statId;
    }

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setStatDate(Date statDate)
    {
        this.statDate = statDate;
    }

    public Date getStatDate()
    {
        return statDate;
    }

    public void setShareCount(Integer shareCount)
    {
        this.shareCount = shareCount;
    }

    public Integer getShareCount()
    {
        return shareCount;
    }

    public void setClickCount(Integer clickCount)
    {
        this.clickCount = clickCount;
    }

    public Integer getClickCount()
    {
        return clickCount;
    }

    public void setSignupCount(Integer signupCount)
    {
        this.signupCount = signupCount;
    }

    public Integer getSignupCount()
    {
        return signupCount;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("statId", getStatId())
            .append("memberId", getMemberId())
            .append("statDate", getStatDate())
            .append("shareCount", getShareCount())
            .append("clickCount", getClickCount())
            .append("signupCount", getSignupCount())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .toString();
    }
}
