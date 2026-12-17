package com.ruoyi.common.utils;

import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.exception.ServiceException;

/** Validate raw admin credentials before hashing; keep all writers compatible with login. */
public final class PasswordPolicy {
    private PasswordPolicy() { }
    public static void requireValid(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().isEmpty()
                || rawPassword.length() < UserConstants.PASSWORD_MIN_LENGTH
                || rawPassword.length() > UserConstants.PASSWORD_MAX_LENGTH) {
            throw new ServiceException("密码长度必须为" + UserConstants.PASSWORD_MIN_LENGTH + "至"
                    + UserConstants.PASSWORD_MAX_LENGTH + "个字符，且不能为空白", 400);
        }
    }
}
