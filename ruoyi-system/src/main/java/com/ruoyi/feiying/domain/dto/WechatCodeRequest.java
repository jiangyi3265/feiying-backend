package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** A one-use wx.login code, not a phone-number authorization code. */
public class WechatCodeRequest extends MemberIdentityRequest
{
    @NotBlank(message = "请重新获取微信登录凭证")
    @Size(max = 128, message = "微信登录凭证格式不正确")
    private String code;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
}
