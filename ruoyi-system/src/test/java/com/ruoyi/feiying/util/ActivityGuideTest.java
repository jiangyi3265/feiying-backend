package com.ruoyi.feiying.util;

import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.vo.AppActivityVo;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActivityGuideTest {
    @Test void optionalImageCanBeSavedExposedAndClearedWithoutChangingArticle() {
        FyActivity activity = new FyActivity();
        BusinessValidator validator = new BusinessValidator();
        validator.validate(activity, false);
        assertNull(activity.getGuideQrImage());
        activity.setOfficialArticleUrl("https://mp.weixin.qq.com/s/test");
        activity.setGuideQrImage(" /profile/upload/2026/09/19/路书 二维码.PNG ");
        validator.validate(activity, false);
        assertEquals("/profile/upload/2026/09/19/路书 二维码.PNG", AppActivityVo.from(activity, false).getGuideQrImage());
        activity.setGuideQrImage(" ");
        validator.validate(activity, false);
        assertEquals("", activity.getGuideQrImage());
        assertEquals("https://mp.weixin.qq.com/s/test", activity.getOfficialArticleUrl());
    }
    @Test void rejectsNonImageFilesAndUnuploadedPaths() {
        for (String value : new String[] {"javascript:alert(1)", "http://example.com/a.png", "https://example.com/a.png", "/static/test.png", "/profile/upload/../a.png", "/profile/upload/video.mp4", "/profile/upload/a.svg", "/profile/upload/a.png?x=y", "/profile/upload/a\nb.png"}) {
            FyActivity activity = new FyActivity(); activity.setGuideQrImage(value);
            assertThrows(ServiceException.class, () -> new BusinessValidator().validate(activity, false), value);
        }
    }
}
