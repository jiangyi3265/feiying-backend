package com.ruoyi.feiying.domain;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 活动报名对象 fy_signup
 *
 * @author feiying
 */
public class FySignup extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 报名ID */
    @Excel(name = "报名ID")
    private Long signupId;

    /** 报名单号 */
    @Excel(name = "报名单号")
    private String signupNo;

    /** 客户端请求ID，用于防止重复提交 */
    private String requestId;

    /** 新版报名流程校验标识，不持久化 */
    private Integer signupVersion;

    public Integer getSignupVersion() { return signupVersion; }
    public void setSignupVersion(Integer signupVersion) { this.signupVersion = signupVersion; }

    /** 活动ID */
    @Excel(name = "活动ID")
    private Long activityId;

    /** 活动名称 */
    @Excel(name = "活动名称")
    private String activityName;

    /** 会员ID */
    @Excel(name = "会员ID")
    private Long memberId;

    /** 报名车辆 */
    @Excel(name = "报名车辆")
    private Long vehicleId;

    /** 联系人 */
    @Excel(name = "联系人")
    private String contactName;

    /** 联系电话 */
    @Excel(name = "联系电话")
    private String phone;

    /** 同行人数 */
    @Excel(name = "参加人数（含联系人）")
    private Integer peopleNum;

    private List<SignupCompanion> companions;
    private Integer companionsVersion;
    @Excel(name = "同行人名单（不含联系人）", width = 60, wrapText = true)
    private String companionsText;

    public List<SignupCompanion> getCompanions() { return companions; }
    public void setCompanions(List<SignupCompanion> value) { companions = value; refreshCompanionsText(); }
    public Integer getCompanionsVersion() { return companionsVersion; }
    public void setCompanionsVersion(Integer value) { companionsVersion = value; }
    public String getCompanionsText() { return companionsText; }
    private void refreshCompanionsText()
    {
        companionsText = companions == null ? (peopleNum != null && peopleNum > 1 ? "同行人名单待补充" : "无同行人")
            : companions.stream().filter(java.util.Objects::nonNull).map(p -> p.getName() + "（" + p.getRelation() + "）" +
                (p.getPhone() == null || p.getPhone().isEmpty() ? " 联系报名联系人" : " " + p.getPhone()))
                .collect(Collectors.joining("；"));
        if (companions != null && companions.isEmpty()) companionsText = "无同行人";
    }

    /** 报名金额 */
    @Excel(name = "报名金额")
    private BigDecimal amount;

    /** 报名状态 */
    @Excel(name = "报名状态")
    private String signupStatus;

    public void setSignupId(Long signupId)
    {
        this.signupId = signupId;
    }

    public Long getSignupId()
    {
        return signupId;
    }

    public void setSignupNo(String signupNo)
    {
        this.signupNo = signupNo;
    }

    public String getSignupNo()
    {
        return signupNo;
    }

    public void setRequestId(String requestId)
    {
        this.requestId = requestId;
    }

    public String getRequestId()
    {
        return requestId;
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

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setVehicleId(Long vehicleId)
    {
        this.vehicleId = vehicleId;
    }

    public Long getVehicleId()
    {
        return vehicleId;
    }

    public void setContactName(String contactName)
    {
        this.contactName = contactName;
    }

    public String getContactName()
    {
        return contactName;
    }

    public void setPhone(String phone)
    {
        this.phone = phone;
    }

    public String getPhone()
    {
        return phone;
    }

    public void setPeopleNum(Integer peopleNum)
    {
        this.peopleNum = peopleNum;
        refreshCompanionsText();
    }

    public Integer getPeopleNum()
    {
        return peopleNum;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setSignupStatus(String signupStatus)
    {
        this.signupStatus = signupStatus;
    }

    public String getSignupStatus()
    {
        return signupStatus;
    }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("signupId", getSignupId())
            .append("signupNo", getSignupNo())
            .append("requestId", getRequestId())
            .append("activityId", getActivityId())
            .append("activityName", getActivityName())
            .append("memberId", getMemberId())
            .append("vehicleId", getVehicleId())
            .append("contactName", getContactName())
            .append("phone", getPhone())
            .append("peopleNum", getPeopleNum())
            .append("amount", getAmount())
            .append("signupStatus", getSignupStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
