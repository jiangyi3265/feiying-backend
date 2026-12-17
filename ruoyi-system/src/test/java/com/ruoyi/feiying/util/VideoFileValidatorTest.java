package com.ruoyi.feiying.util;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.VideoFileValidator;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VideoFileValidatorTest {
    private MultipartFile file(String name, byte[] bytes) throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn(name);
        when(file.getSize()).thenReturn((long) bytes.length);
        when(file.isEmpty()).thenReturn(bytes.length == 0);
        when(file.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(bytes));
        return file;
    }
    private byte[] box(String type, byte[] data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream writer = new DataOutputStream(out);
        writer.writeInt(8 + data.length); writer.writeBytes(type); writer.write(data);
        return out.toByteArray();
    }
    private byte[] container() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(box("ftyp", "isom0000iso2mp41".getBytes(StandardCharsets.US_ASCII)));
        out.write(box("moov", new byte[32])); out.write(box("mdat", new byte[64]));
        return out.toByteArray();
    }
    @Test void acceptsCompleteContainerStructure() throws Exception {
        VideoFileValidator.validate(file("演示.MP4", container()));
    }
    @Test void acceptsFull1GiBAndKeepsDefaultUploadsAt50MiB() throws Exception {
        assertEquals(1073741824L, VideoFileValidator.getMaxSize());
        byte[] prefix = container();
        long padding = 1073741824L - prefix.length;
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        header.write(prefix);
        DataOutputStream writer = new DataOutputStream(header);
        writer.writeInt((int) padding); writer.writeBytes("free");
        MultipartFile large = mock(MultipartFile.class);
        when(large.getSize()).thenReturn(1073741824L);
        when(large.getOriginalFilename()).thenReturn("large.mp4");
        // Streaming padding tests the actual box length without allocating 1GB.
        when(large.getInputStream()).thenAnswer(invocation -> new SequenceInputStream(new ByteArrayInputStream(header.toByteArray()), new InputStream() {
            long remaining = padding - 8;
            public int read() { if (remaining == 0) return -1; remaining--; return 0; }
            public long skip(long n) { long count = Math.min(n, remaining); remaining -= count; return count; }
        }));
        assertDoesNotThrow(() -> VideoFileValidator.validate(large));
        assertDoesNotThrow(() -> com.ruoyi.common.utils.file.FileUploadUtils.assertAllowed(large, new String[]{"mp4"}, VideoFileValidator.MAX_SIZE));
        assertThrows(com.ruoyi.common.exception.file.FileSizeLimitExceededException.class,
                () -> com.ruoyi.common.utils.file.FileUploadUtils.assertAllowed(large, new String[]{"mp4"}));
    }
    @Test void rejectsRenamedFilesEmptyAndMissingVideoPayload() throws Exception {
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(file("renamed.mp4", "not a video".getBytes())));
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(file("empty.mp4", new byte[0])));
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(file("wrong.mov", container())));
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(file("missing.mp4", box("ftyp", "isom0000mp41".getBytes()))));
    }
    @Test void rejectsTruncatedBoxesAndOversizeWithoutReadingBody() throws Exception {
        byte[] valid = container();
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(file("cut.mp4", java.util.Arrays.copyOf(valid, valid.length-1))));
        MultipartFile huge = mock(MultipartFile.class);
        when(huge.getSize()).thenReturn(VideoFileValidator.MAX_SIZE + 1);
        assertThrows(ServiceException.class, () -> VideoFileValidator.validate(huge));
        verify(huge, never()).getInputStream();
    }
}
