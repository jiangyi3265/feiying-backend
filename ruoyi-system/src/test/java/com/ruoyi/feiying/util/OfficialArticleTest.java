package com.ruoyi.feiying.util;

import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.vo.AppActivityVo;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OfficialArticleTest {
    private static final String URL = "https://mp.weixin.qq.com/s/uNnO570nE1eygr_SM13OlA";
    @Test void acceptsPublishedShortAndQueryLinks() {
        assertEquals(URL, OfficialArticleUrl.normalize(" " + URL + " "));
        String longUrl = "https://mp.weixin.qq.com/s?__biz=abc%3D%3D&mid=123&idx=1&sn=abc#rd";
        assertEquals(longUrl, OfficialArticleUrl.normalize(longUrl.replace("&", "&amp;")));
    }
    @Test void preservesOmissionAllowsClearAndIncludesLinkInPublicDto() {
        FyActivity activity = new FyActivity();
        new BusinessValidator().validate(activity, false);
        assertNull(activity.getOfficialArticleUrl());
        activity.setOfficialArticleUrl("  ");
        new BusinessValidator().validate(activity, false);
        assertEquals("", activity.getOfficialArticleUrl());
        activity.setOfficialArticleUrl(URL);
        new BusinessValidator().validate(activity, false);
        assertEquals(URL, AppActivityVo.from(activity, false).getOfficialArticleUrl());
    }
    @Test void rejectsArbitraryUrlsPreviewLinksAndHostSpoofing() {
        for (String bad : new String[] {
                "http://mp.weixin.qq.com/s/abc", "javascript:alert(1)", "//mp.weixin.qq.com/s/abc",
                "https://mp.weixin.qq.com.evil.com/s/abc", "https://mp.weixin.qq.com@evil.com/s/abc",
                "https://evil.com@mp.weixin.qq.com/s/abc", "https://mp.weixin.qq.com:443/s/abc",
                "https://mp.weixin.qq.com/s/../other", "https://mp.weixin.qq.com/s%2fabc",
                "https://mp.weixin.qq.com/s?foo=bar", "https://mp.weixin.qq.com/preview/abc",
                URL + "\n?x=y", URL + "?x=%XX", URL + "?x=<script>", URL + "?x=" + new String(new char[2048]).replace('\0', 'a')
        }) assertThrows(ServiceException.class, () -> OfficialArticleUrl.normalize(bad), bad);
    }
}
