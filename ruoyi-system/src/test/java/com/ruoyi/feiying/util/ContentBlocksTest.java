package com.ruoyi.feiying.util;

import java.util.*;
import com.alibaba.fastjson2.JSON;
import com.ruoyi.feiying.domain.ContentBlock;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContentBlocksTest {
    private ContentBlock block(String type, String text, String src) {
        ContentBlock block = new ContentBlock(); block.setType(type); block.setText(text); block.setSrc(src); return block;
    }
    @Test void preservesOrderPlainTextAndUploadedImages() {
        List<ContentBlock> input = Arrays.asList(block("heading", " 沙漠日落 ", null), block("text", "第一段\n第二段 <script>alert(1)</script>", null), block("image", "实拍", "/profile/upload/2026/09/19/风景 照片.png"));
        List<ContentBlock> result = ContentBlocks.normalize(input);
        assertEquals(3, result.size()); assertEquals("沙漠日落", result.get(0).getText());
        assertEquals(input.get(1).getText(), result.get(1).getText()); // Rendered as text on every client.
        assertTrue(result.get(2).getSrc().endsWith("风景 照片.png"));
        assertEquals(JSON.toJSONString(result), JSON.toJSONString(JSON.parseArray(JSON.toJSONString(result), ContentBlock.class)));
    }
    @Test void rejectsNonUploadedOrUnsafeImagesAndUnknownTypes() {
        for (String path : Arrays.asList("https://example.com/a.png", "data:image/png;base64,xx", "javascript:alert(1)", "/profile/upload/../a.png", "/profile/upload/a.svg", "", "/profile/upload/a.png?redirect=x"))
            assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.singletonList(block("image", "", path))), path);
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.singletonList(block("html", "<img>", null))));
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.singletonList(null)));
    }
    @Test void boundsContentAndMaintainsLegacySummary() {
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.nCopies(21, block("image", "", "/profile/upload/a.jpg"))));
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.nCopies(61, block("text", "a", null))));
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.singletonList(block("text", String.join("", Collections.nCopies(4001,"a")), null))));
        assertThrows(ServiceException.class, () -> ContentBlocks.normalize(Collections.nCopies(6, block("text", String.join("", Collections.nCopies(4000,"a")), null))));
        assertNull(ContentBlocks.normalize(null));
        FyActivity activity = new FyActivity(); activity.setIntro("旧介绍");
        BusinessValidator validator = new BusinessValidator(); validator.validate(activity, false);
        assertEquals("旧介绍", activity.getIntro());
        activity.setIntroBlocks(Arrays.asList(block("heading", "标题", null), block("text", "正文", null)));
        validator.validate(activity, false); assertEquals("标题\n正文", activity.getIntro());
        activity.setIntroBlocks(Collections.emptyList()); validator.validate(activity, false); assertEquals("", activity.getIntro());
    }
}
