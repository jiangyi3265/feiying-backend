package com.ruoyi.feiying.domain.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** 用户端密码注册与登录请求。手机号仅作为账号标识，短信验证接入前不声称已核验归属。 */
public class AppAuthRequest extends MemberIdentityRequest
{
    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的11位手机号")
    private String phone;

    @NotBlank(message = "请输入密码")
    @Size(min = 8, max = 64, message = "密码长度需为8至64位")
    private String password;

    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickName;

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }
}
