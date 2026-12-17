package com.ruoyi.feiying.util;

import com.ruoyi.common.utils.SecurityUtils;

/**
 * 操作人工具
 *
 * 后台接口由登录管理员触发，用户端接口为匿名调用，统一在这里取值避免匿名请求抛异常。
 *
 * @author feiying
 */
public class OperatorUtils
{
    /** 用户端匿名操作标识 */
    public static final String APP_OPERATOR = "app";

    public static String current()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            return APP_OPERATOR;
        }
    }
}
