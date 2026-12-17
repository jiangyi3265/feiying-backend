package com.ruoyi.common.core.domain.model;

import javax.validation.constraints.*;
import com.ruoyi.common.xss.Xss;

/** Explicit personal-profile whitelist. Account/security fields are not writable here. */
public class ProfileUpdateRequest
{
    @NotBlank(message = "用户昵称不能为空")
    @Size(max = 30, message = "用户昵称不能超过30个字符")
    @Xss(message = "用户昵称不能包含脚本字符")
    public String nickName;

    @Email(message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱长度不能超过50个字符")
    public String email;

    @Pattern(regexp = "^$|^1[3-9][0-9]{9}$", message = "手机号码格式不正确")
    public String phonenumber;

    @Pattern(regexp = "^[012]$", message = "性别不合法")
    public String sex;
}
