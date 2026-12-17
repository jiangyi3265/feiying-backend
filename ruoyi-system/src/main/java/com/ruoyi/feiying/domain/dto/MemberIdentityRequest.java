package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.Size;
import com.ruoyi.feiying.domain.FyMember;

/** 新会员单独确认的本人保险资料；普通登录不要求重复提交。 */
public class MemberIdentityRequest
{
    @Size(max = 50, message = "真实姓名不能超过50个字符")
    private String realName;
    @Size(max = 18, message = "请填写18位居民身份证号")
    private String idCard;
    private Boolean identityConfirmed;

    public String getRealName() { return realName; }
    public void setRealName(String value) { realName = value; }
    public String getIdCard() { return idCard; }
    public void setIdCard(String value) { idCard = value; }
    public Boolean getIdentityConfirmed() { return identityConfirmed; }
    public void setIdentityConfirmed(Boolean value) { identityConfirmed = value; }
    public FyMember toMember() {
        FyMember member = new FyMember();
        member.setRealName(realName); member.setIdCard(idCard); member.setIdentityConfirmed(identityConfirmed);
        return member;
    }
}
