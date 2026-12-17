package com.ruoyi.feiying.domain;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 飞鹰会员对象 fy_member
 *
 * @author feiying
 */
public class FyMember extends BaseEntity
{
    private static final long serialVersionUID = 1L;
    public static final String DEFAULT_NICK_NAME = "寰球会员";

    @Excel(name = "真实姓名")
    private String realName;
    @Excel(name = "生日")
    private String birthday;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String idCard;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Boolean identityConfirmed;
    @JsonIgnore
    private String idCardCipher;
    @JsonIgnore
    private String idCardLast4;
    @JsonIgnore
    private java.util.Date identityConsentTime;
    @Excel(name = "身份证号（脱敏）")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String idCardMasked;
    private String birthdayWindow;
    @JsonIgnore
    private java.util.List<String> birthdayDates;

    public String getRealName() { return realName; }
    public void setRealName(String value) { realName = value; }
    public String getBirthday() { return birthday; }
    public void setBirthday(String value) { birthday = value; }
    public String getIdCard() { return idCard; }
    public void setIdCard(String value) { idCard = value; }
    public Boolean getIdentityConfirmed() { return identityConfirmed; }
    public void setIdentityConfirmed(Boolean value) { identityConfirmed = value; }
    public String getIdCardCipher() { return idCardCipher; }
    public void setIdCardCipher(String value) { idCardCipher = value; }
    public String getIdCardLast4() { return idCardLast4; }
    public void setIdCardLast4(String value) { idCardLast4 = value; idCardMasked = getIdCardMasked(); }
    public java.util.Date getIdentityConsentTime() { return identityConsentTime; }
    public void setIdentityConsentTime(java.util.Date value) { identityConsentTime = value; }
    public String getIdCardMasked() { return idCardLast4 == null || idCardLast4.isEmpty() ? "" : "**************" + idCardLast4; }
    public String getBirthdayWindow() { return birthdayWindow; }
    public void setBirthdayWindow(String value) { birthdayWindow = value; }
    public java.util.List<String> getBirthdayDates() { return birthdayDates; }
    public void setBirthdayDates(java.util.List<String> value) { birthdayDates = value; }
    public Integer getBirthdayInDays() {
        return birthday == null || birthday.isEmpty() ? null : com.ruoyi.feiying.service.MemberIdentityService.birthdayInDays(birthday, com.ruoyi.feiying.service.MemberIdentityService.today());
    }

    /** 会员ID */
    @Excel(name = "会员ID")
    private Long memberId;

    /** 微信openid */
    @Excel(name = "微信openid")
    private String openId;

    /** 手机号 */
    @Excel(name = "手机号")
    private String phone;

    /** 密码哈希，只用于认证，禁止序列化和导出 */
    @JsonIgnore
    private String passwordHash;

    /** Initial credential for admin-created accounts; never returned or exported. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    /** 昵称 */
    @Excel(name = "昵称")
    private String nickName;

    /** 头像 */
    @Excel(name = "头像")
    private String avatar;

    /** 会员等级 */
    @Excel(name = "会员等级")
    private String levelName;

    /** 累计收益 */
    @Excel(name = "累计收益")
    private BigDecimal earnings;

    /** 可提现金额 */
    @Excel(name = "可提现金额")
    private BigDecimal withdrawable;

    /** 累计分享 */
    @Excel(name = "累计分享")
    private Integer shareCount;

    /** 邀请访客 */
    @Excel(name = "邀请访客")
    private Integer visitCount;

    /** 报名转化 */
    @Excel(name = "报名转化")
    private Integer convertCount;

    /** 状态 */
    @Excel(name = "状态")
    private String status;

    public void setMemberId(Long memberId)
    {
        this.memberId = memberId;
    }

    public Long getMemberId()
    {
        return memberId;
    }

    public void setOpenId(String openId)
    {
        this.openId = openId;
    }

    public String getOpenId()
    {
        return openId;
    }

    public void setPhone(String phone)
    {
        this.phone = phone;
    }

    public String getPhone()
    {
        return phone;
    }

    public void setPasswordHash(String passwordHash)
    {
        this.passwordHash = passwordHash;
    }

    public String getPasswordHash()
    {
        return passwordHash;
    }

    public void setNickName(String nickName)
    {
        this.nickName = nickName;
    }

    public String getNickName()
    {
        return nickName;
    }

    public void setAvatar(String avatar)
    {
        this.avatar = avatar;
    }

    public String getAvatar()
    {
        return avatar;
    }

    public void setLevelName(String levelName)
    {
        this.levelName = levelName;
    }

    public String getLevelName()
    {
        return levelName;
    }

    public void setEarnings(BigDecimal earnings)
    {
        this.earnings = earnings;
    }

    public BigDecimal getEarnings()
    {
        return earnings;
    }

    public void setWithdrawable(BigDecimal withdrawable)
    {
        this.withdrawable = withdrawable;
    }

    public BigDecimal getWithdrawable()
    {
        return withdrawable;
    }

    public void setShareCount(Integer shareCount)
    {
        this.shareCount = shareCount;
    }

    public Integer getShareCount()
    {
        return shareCount;
    }

    public void setVisitCount(Integer visitCount)
    {
        this.visitCount = visitCount;
    }

    public Integer getVisitCount()
    {
        return visitCount;
    }

    public void setConvertCount(Integer convertCount)
    {
        this.convertCount = convertCount;
    }

    public Integer getConvertCount()
    {
        return convertCount;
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
            .append("memberId", getMemberId())
            .append("openId", getOpenId())
            .append("phone", getPhone())
            .append("nickName", getNickName())
            .append("avatar", getAvatar())
            .append("levelName", getLevelName())
            .append("earnings", getEarnings())
            .append("withdrawable", getWithdrawable())
            .append("shareCount", getShareCount())
            .append("visitCount", getVisitCount())
            .append("convertCount", getConvertCount())
            .append("status", getStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .append("remark", getRemark())
            .toString();
    }
}
