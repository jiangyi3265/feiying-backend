package com.ruoyi.common.utils.file;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.exception.ServiceException;

/** Bounded MP4 container validation; a filename or MIME label alone is insufficient. */
public final class VideoFileValidator {
    public static final long MAX_SIZE = 1024L * 1024 * 1024;
    private VideoFileValidator() {}
    // Keep upload callers from retaining an older inlined limit during incremental builds.
    public static long getMaxSize() { return MAX_SIZE; }
    public static void validate(MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new ServiceException("视频文件为空，请重新选择完整视频", 400);
        if (file.getSize() > MAX_SIZE)
            throw new ServiceException("视频不得超过1GB（1024MB），请压缩后上传（可保留完整时长）", 400);
        if (file.getOriginalFilename() == null || !file.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".mp4"))
            throw new ServiceException("请上传 MP4 视频", 400);
        boolean format = false, metadata = false, media = false;
        long remaining = file.getSize();
        int boxes = 0;
        try (DataInputStream in = new DataInputStream(file.getInputStream())) {
            while (remaining > 0) {
                if (remaining < 8 || ++boxes > 10000) throw new IOException("Invalid MP4 box");
                long size = Integer.toUnsignedLong(in.readInt());
                byte[] typeBytes = new byte[4]; in.readFully(typeBytes);
                String type = new String(typeBytes, StandardCharsets.US_ASCII);
                long header = 8;
                if (size == 1) { if (remaining < 16) throw new IOException("Invalid extended box"); size = in.readLong(); header = 16; }
                if (size == 0) size = remaining;
                if (size < header || size > remaining) throw new IOException("Truncated MP4");
                long payload = size - header;
                if ("ftyp".equals(type)) {
                    if (payload < 8 || payload > 1024) throw new IOException("Invalid format box");
                    byte[] brands = new byte[(int) payload]; in.readFully(brands);
                    String major = new String(brands, 0, 4, StandardCharsets.US_ASCII);
                    format = major.startsWith("iso") || major.startsWith("mp4") || major.equals("avc1") || major.equals("M4V ");
                } else {
                    if ("moov".equals(type) && payload > 8) metadata = true;
                    if ("mdat".equals(type) && payload > 0) media = true;
                    while (payload > 0) {
                        long skipped = in.skip(payload);
                        if (skipped <= 0) { if (in.read() < 0) throw new IOException("Truncated MP4"); skipped = 1; }
                        payload -= skipped;
                    }
                }
                remaining -= size;
            }
            if (!format || !metadata || !media) throw new IOException("Missing MP4 content");
        } catch (IOException e) { throw new ServiceException("视频内容不是完整 MP4，请重新导出后上传", 400); }
    }
}
