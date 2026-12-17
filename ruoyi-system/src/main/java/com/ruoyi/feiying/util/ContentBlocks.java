package com.ruoyi.feiying.util;

import java.util.ArrayList;
import java.util.List;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.ContentBlock;

/** Explicitly bounded text/image blocks avoid arbitrary HTML, CSS and external image injection. */
public final class ContentBlocks {
    private ContentBlocks() { }
    public static List<ContentBlock> normalize(List<ContentBlock> input) {
        if (input == null) return null; // Omitted by older clients: preserve the existing article.
        if (input.size() > 60) fail("图文内容最多60段");
        List<ContentBlock> result = new ArrayList<>();
        int pictures = 0, characters = 0;
        for (ContentBlock item : input) {
            if (item == null) fail("图文内容格式不正确");
            ContentBlock block = new ContentBlock();
            block.setType(item.getType());
            if ("image".equals(item.getType())) {
                String src = MediaPath.normalize(item.getSrc(), "正文图片");
                if (src == null || !src.matches("(?i)^/profile/upload/[^?#]+\\.(png|jpe?g)$"))
                    fail("正文图片请通过上传按钮添加 PNG 或 JPG 图片");
                if (++pictures > 20) fail("每篇图文最多20张图片");
                block.setSrc(src);
                String caption = item.getText() == null ? "" : item.getText().trim();
                if (caption.length() > 200) fail("图片说明最多200字");
                block.setText(caption);
            } else if ("text".equals(item.getType()) || "heading".equals(item.getType())) {
                String text = item.getText() == null ? "" : item.getText().trim();
                if (text.length() > ("heading".equals(item.getType()) ? 100 : 4000))
                    fail("小标题最多100字，每段正文最多4000字");
                if (text.isEmpty()) continue;
                block.setText(text);
            } else fail("仅支持小标题、文字和图片内容");
            characters += block.getText().length();
            if (characters > 20000) fail("每篇图文总文字不能超过20000字");
            result.add(block);
        }
        return result;
    }
    /** Keep older mini-programs and existing exports readable without exposing JSON. */
    public static String summary(List<ContentBlock> blocks, int limit) {
        StringBuilder text = new StringBuilder();
        for (ContentBlock block : blocks) {
            if (!block.getText().isEmpty()) {
                if (text.length() > 0) text.append('\n');
                text.append(block.getText());
            }
        }
        int end = Math.min(text.length(), limit);
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return text.substring(0, end);
    }
    private static void fail(String message) { throw new ServiceException(message); }
}
