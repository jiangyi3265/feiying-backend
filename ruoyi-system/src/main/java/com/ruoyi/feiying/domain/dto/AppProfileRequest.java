package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** 用户端可自行修改的公开资料字段。 */
public class AppProfileRequest
{
    private String realName;
    private String birthday;
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String idCard;
    private Boolean identityConfirmed;
    public String getRealName() { return realName; }
    public void setRealName(String value) { realName = value; }
    public String getBirthday() { return birthday; }
    public void setBirthday(String value) { birthday = value; }
    public String getIdCard() { return idCard; }
    public void setIdCard(String value) { idCard = value; }
    public Boolean getIdentityConfirmed() { return identityConfirmed; }
    public void setIdentityConfirmed(Boolean value) { identityConfirmed = value; }
    @NotBlank(message = "昵称不能为空")
    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickName;

    /**
     * 头像地址，仅接受 /app/upload/image 返回的路径或随包素材。
     * null 表示本次不修改头像，空串表示恢复默认头像。
     */
    @Size(max = 255, message = "头像地址过长")
    private String avatar;

    /**
     * 联系手机号。微信一键登录的会员没有登录手机号，报名联系方式取这里。
     * null 表示本次不修改，空串表示清空。
     */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "请输入正确的手机号")
    private String phone;

    public String getNickName()
    {
        return nickName;
    }

    public void setNickName(String nickName)
    {
        this.nickName = nickName;
    }

    public String getAvatar()
    {
        return avatar;
    }

    public void setAvatar(String avatar)
    {
        this.avatar = avatar;
    }

    public String getPhone()
    {
        return phone;
    }

    public void setPhone(String phone)
    {
        this.phone = phone;
    }
}
