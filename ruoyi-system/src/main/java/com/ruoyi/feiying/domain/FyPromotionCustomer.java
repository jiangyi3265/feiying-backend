package com.ruoyi.feiying.domain;

import java.math.BigDecimal;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 推广客户佣金对象 fy_promotion_customer
 *
 * @author feiying
 */
public class FyPromotionCustomer extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 客户ID */
    @Excel(name = "客户ID")
    private Long customerId;

    /** 推广会员 */
    @Excel(name = "推广会员")
    private Long memberId;

    /** 客户昵称 */
    @Excel(name = "客户昵称")
    private String customerName;

    /** 参与活动 */
    @Excel(name = "参与活动")
    private Long activityId;

    /** 活动名称 */
    @Excel(name = "活动名称")
    private String activityName;

    /** 展示图 */
    @Excel(name = "展示图")
    private String image;

    /** 佣金 */
    @Excel(name = "佣金")
    private BigDecimal commission;

    /** 结算状态 */
    @Excel(name = "结算状态")
    private String settleStatus;

    public void setCustomerId(Long customerId)
    {
        this.customerId = customerId;
    }

    public Long getCustomerId()
    {
        return customerId;
    }

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setCustomerName(String customerName)
    {
        this.customerName = customerName;
    }

    public String getCustomerName()
    {
        return customerName;
    }

    public void setActivityId(Long activityId)
    {
        this.activityId = activityId;
    }

    public Long getActivityId()
    {
        return activityId;
    }

    public void setActivityName(String activityName)
    {
        this.activityName = activityName;
    }

    public String getActivityName()
    {
        return activityName;
    }

    public void setImage(String image)
    {
        this.image = image;
    }

    public String getImage()
    {
        return image;
    }

    public void setCommission(BigDecimal commission)
    {
        this.commission = commission;
    }

    public BigDecimal getCommission()
    {
        return commission;
    }

    public void setSettleStatus(String settleStatus)
    {
        this.settleStatus = settleStatus;
    }

    public String getSettleStatus()
    {
        return settleStatus;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("customerId", getCustomerId())
            .append("memberId", getMemberId())
            .append("customerName", getCustomerName())
            .append("activityId", getActivityId())
            .append("activityName", getActivityName())
            .append("image", getImage())
            .append("commission", getCommission())
            .append("settleStatus", getSettleStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
