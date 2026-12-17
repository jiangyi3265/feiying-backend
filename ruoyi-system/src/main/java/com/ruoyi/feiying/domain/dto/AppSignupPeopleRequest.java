package com.ruoyi.feiying.domain.dto;

import java.math.BigDecimal;
import java.util.List;
import com.ruoyi.feiying.domain.SignupCompanion;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/** 修改已有报名的人数；原人数和金额用于识别过期页面，金额始终由服务端计算。 */
public class AppSignupPeopleRequest
{
    @NotNull(message = "请选择参加人数")
    @Min(value = 1, message = "参加人数需为1至8人")
    @Max(value = 8, message = "参加人数需为1至8人")
    private Integer peopleNum;

    @NotNull(message = "请刷新报名详情后重试")
    @Min(1)
    @Max(8)
    private Integer expectedPeopleNum;

    @NotNull(message = "请刷新报名详情后重试")
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal expectedAmount;

    private List<SignupCompanion> companions;
    private Integer expectedCompanionsVersion;
    private Integer companionIdentityVersion;
    public Integer getCompanionIdentityVersion() { return companionIdentityVersion; }
    public void setCompanionIdentityVersion(Integer value) { companionIdentityVersion = value; }
    public List<SignupCompanion> getCompanions() { return companions; }
    public void setCompanions(List<SignupCompanion> value) { companions = value; }
    public Integer getExpectedCompanionsVersion() { return expectedCompanionsVersion; }
    public void setExpectedCompanionsVersion(Integer value) { expectedCompanionsVersion = value; }

    public Integer getPeopleNum() { return peopleNum; }
    public void setPeopleNum(Integer peopleNum) { this.peopleNum = peopleNum; }
    public Integer getExpectedPeopleNum() { return expectedPeopleNum; }
    public void setExpectedPeopleNum(Integer expectedPeopleNum) { this.expectedPeopleNum = expectedPeopleNum; }
    public BigDecimal getExpectedAmount() { return expectedAmount; }
    public void setExpectedAmount(BigDecimal expectedAmount) { this.expectedAmount = expectedAmount; }
}
