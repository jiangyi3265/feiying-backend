package com.ruoyi.feiying.util;

import java.util.regex.Pattern;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;

/**
 * 媒体路径校验。
 *
 * 三端只承认三类图片/视频地址，其余一律拒绝：既避免后台被填入任意字符串后
 * 用户端拿到空白图，也避免把 http 明文地址带进小程序。
 *
 * <ul>
 * <li>/profile/upload/... 后台或会员上传的文件，由后端静态目录提供</li>
 * <li>/static/... 随小程序包发布的内置素材</li>
 * <li>https://... 外部素材，必须是 HTTPS</li>
 * </ul>
 *
 * @author feiying
 */
public final class MediaPath
{
    /** 后缀白名单，与上传接口放行的类型保持一致 */
    private static final String SUFFIX = "\\.(?:png|jpg|jpeg|webp|gif|bmp|mp4|mov)$";

    /**
     * 路径片段允许的字符。
     *
     * 后台 /common/upload 保留原始文件名，运营的文件名里中文、空格都很常见
     * （「微信图片 2026.png」「IMG 001.jpg」），所以这里只排除会改变 URL 结构
     * 或能注进 HTML 的字符，空格和非 ASCII 一律放行——由客户端渲染时做百分号编码。
     * 控制字符另行在 isAllowed 里排除，不写进字符类，免得正则里全是转义。
     */
    private static final String SEGMENT = "[^\"'<>\\\\?#]";

    /** 上传目录：/profile/upload/2026/09/14/xxx_20260914.png */
    private static final Pattern UPLOADED = Pattern
            .compile("^/profile/upload/" + SEGMENT + "{1,180}" + SUFFIX, Pattern.CASE_INSENSITIVE);

    /** 随包素材：/static/images/xxx.jpg */
    private static final Pattern BUNDLED = Pattern
            .compile("^/static/" + SEGMENT + "{1,120}" + SUFFIX, Pattern.CASE_INSENSITIVE);

    /** 外部素材，仅 HTTPS */
    private static final Pattern EXTERNAL = Pattern
            .compile("^https://[0-9A-Za-z._-]{1,120}(?::\\d{1,5})?/[^\\s\"'<>\\\\]{0,400}$");

    private MediaPath()
    {
    }

    /**
     * 校验并归一化一个媒体地址，空值按“未设置”处理返回空串。
     *
     * @param value 待校验地址
     * @param label 字段中文名，用于错误提示
     * @return 去掉首尾空白后的地址
     */
    public static String normalize(String value, String label)
    {
        String trimmed = StringUtils.trim(value);
        if (StringUtils.isEmpty(trimmed))
        {
            return "";
        }
        if (trimmed.length() > 255)
        {
            throw new ServiceException(label + "地址过长，请改用上传方式", 400);
        }
        if (!isAllowed(trimmed))
        {
            throw new ServiceException(label + "请上传本地文件，或填写以 https:// 开头的地址", 400);
        }
        return trimmed;
    }

    /** 只做判断不抛异常，供旁路场景使用。 */
    public static boolean isAllowed(String value)
    {
        if (StringUtils.isEmpty(value) || value.contains(".."))
        {
            return false;
        }
        // 换行、制表符等控制字符不可能出现在合法文件名里，放进去只会污染日志和响应头
        if (value.chars().anyMatch(Character::isISOControl))
        {
            return false;
        }
        return UPLOADED.matcher(value).matches() || BUNDLED.matcher(value).matches()
                || EXTERNAL.matcher(value).matches();
    }
}
