package com.ruoyi.feiying.util;

import java.net.URI;
import com.ruoyi.common.exception.ServiceException;

/** Only published WeChat article links; never fetch or proxy remote content. */
public final class OfficialArticleUrl {
    private OfficialArticleUrl() {}

    public static String normalize(String value) {
        if (value == null) return null; // Omitted field preserves existing links.
        String url = value.trim().replace("&amp;", "&");
        if (url.isEmpty()) return "";
        try {
            URI parsed = new URI(url);
            if (url.length() > 2048 || !url.matches("[\\x21-\\x7E]+")
                    || !"https".equals(parsed.getScheme())
                    || !"mp.weixin.qq.com".equals(parsed.getRawAuthority())
                    || url.matches(".*[<>\"'\\\\].*")) throw new IllegalArgumentException();
            String path = parsed.getRawPath();
            if (!path.matches("/s/[A-Za-z0-9_-]+")) {
                if (!"/s".equals(path) || parsed.getRawQuery() == null) throw new IllegalArgumentException();
                for (String key : new String[] { "__biz", "mid", "idx", "sn" }) {
                    if (!java.util.regex.Pattern.compile("(?:^|&)" + key + "=[^&]+").matcher(parsed.getRawQuery()).find())
                        throw new IllegalArgumentException();
                }
            }
            return url;
        } catch (Exception e) {
            throw new ServiceException("请粘贴已发布的公众号文章 HTTPS 链接（mp.weixin.qq.com/s/…），最多2048个字符");
        }
    }
}
