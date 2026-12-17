package com.ruoyi.feiying.util;

import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import static org.junit.jupiter.api.Assertions.*;

class MediaPathTest
{
    @Test
    void acceptsUploadedBundledAndHttpsPaths()
    {
        assertEquals("/profile/upload/2026/09/14/cover_20260914.png",
                MediaPath.normalize("/profile/upload/2026/09/14/cover_20260914.png", "封面图"));
        assertEquals("/static/images/desert-car.jpg",
                MediaPath.normalize("/static/images/desert-car.jpg", "封面图"));
        assertEquals("https://cdn.example.com/a/b.webp",
                MediaPath.normalize("https://cdn.example.com/a/b.webp", "封面图"));
    }

    @Test
    void keepsChineseUploadFileNamesProducedByTheAdminUploader()
    {
        // 后台 /common/upload 保留原始文件名，运营上传"活动封面.jpg"必须能存下来
        String path = "/profile/upload/2026/09/14/活动封面_20260914.jpg";
        assertEquals(path, MediaPath.normalize(path, "封面图"));
    }

    @Test
    void keepsSpacesInUploadFileNames()
    {
        // 「微信图片 2026.png」「IMG 001.jpg」这类带空格的文件名极其常见，
        // 上传接口原样保留，校验不能把它判成非法（客户端渲染时会做百分号编码）
        for (String path : new String[] {
                "/profile/upload/2026/09/15/中文封面 测试_20260915.png",
                "/profile/upload/2026/09/15/IMG 001.jpg",
                "/profile/upload/2026/09/15/a b c.webp" })
        {
            assertEquals(path, MediaPath.normalize(path, "封面图"), path);
        }
    }

    @Test
    void rejectsControlCharactersInPaths()
    {
        // 放宽字符类之后，换行/制表符仍必须挡住：它们能污染日志和响应头
        String newline = "/profile/upload/2026/09/15/a" + (char) 10 + "b.png";
        String tab = "/profile/upload/2026/09/15/a" + (char) 9 + "b.png";
        assertThrows(ServiceException.class, () -> MediaPath.normalize(newline, "封面图"));
        assertThrows(ServiceException.class, () -> MediaPath.normalize(tab, "封面图"));
    }

    @Test
    void treatsBlankAsCleared()
    {
        assertEquals("", MediaPath.normalize(null, "封面图"));
        assertEquals("", MediaPath.normalize("   ", "封面图"));
    }

    @Test
    void rejectsFreeTextAndUnsafeAddresses()
    {
        for (String bad : new String[] {
                "随便写的字",
                "http://cdn.example.com/a.png",          // 明文 http，小程序不允许
                "javascript:alert(1)",
                "/profile/upload/../../etc/passwd.png",   // 目录穿越
                "/etc/passwd.png",
                "/static/images/a.exe",                   // 后缀不在白名单
                "//evil.example.com/a.png" })
        {
            assertThrows(ServiceException.class, () -> MediaPath.normalize(bad, "封面图"), bad);
        }
    }

    @Test
    void rejectsOverlongAddresses()
    {
        String tooLong = "https://cdn.example.com/" + new String(new char[300]).replace("\0", "a") + ".png";
        assertEquals(400, assertThrows(ServiceException.class, () -> MediaPath.normalize(tooLong, "封面图")).getCode());
    }
}
