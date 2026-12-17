package com.ruoyi.feiying.util;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VideoChunkStoreTest {
    @TempDir Path root;
    VideoChunkStore store;
    @BeforeEach void setup() throws Exception { store = new VideoChunkStore(root.resolve("private"), root.resolve("public")); }
    byte[] video() throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); DataOutputStream d = new DataOutputStream(b);
        d.writeInt(24); d.writeBytes("ftypisom0000iso2mp41");
        d.writeInt(40); d.writeBytes("moov"); d.write(new byte[32]);
        d.writeInt(72); d.writeBytes("mdat"); d.write(new byte[64]);
        return b.toByteArray();
    }
    MultipartFile part(byte[] data) throws Exception {
        MultipartFile f = mock(MultipartFile.class);
        when(f.getSize()).thenReturn((long) data.length);
        when(f.getInputStream()).thenAnswer(i -> new ByteArrayInputStream(data)); return f;
    }
    @Test void persistsAcrossRestartAndRetriesWithoutDuplicatePublicFiles() throws Exception {
        byte[] data = video(); String id = store.start(1, "记录.mp4", data.length);
        store.put(1, id, 0, part(data)); store.put(1, id, 0, part(data));
        setup(); String url = store.complete(1, id);
        assertEquals(url, store.complete(1, id));
        assertArrayEquals(data, Files.readAllBytes(root.resolve("public").resolve(url.substring("/profile/upload/".length()))));
        assertFalse(Files.exists(root.resolve("private").resolve(id).resolve("0.part")));
        store.cancel(1,id);
        assertTrue(Files.exists(root.resolve("public").resolve(url.substring("/profile/upload/".length()))));
    }
    @Test void rejectsOtherUsersTraversalWrongSizeAndMissingChunks() throws Exception {
        byte[] data = video(); String id = store.start(1,"ok.mp4",data.length);
        assertThrows(ServiceException.class, () -> store.put(2,id,0,part(data)));
        assertThrows(ServiceException.class, () -> store.complete(2,id));
        assertThrows(ServiceException.class, () -> store.cancel(2,id));
        assertThrows(ServiceException.class, () -> store.complete(1,"../public"));
        assertThrows(ServiceException.class, () -> store.put(1,id,-1,part(data)));
        assertThrows(ServiceException.class, () -> store.put(1,id,1,part(data)));
        assertThrows(ServiceException.class, () -> store.put(1,id,0,part(new byte[10])));
        assertThrows(ServiceException.class, () -> store.complete(1,id));
    }
    @Test void refusesFakeMp4BeforePublishingAndBoundsUntrustedStream() throws Exception {
        String id = store.start(1,"fake.mp4",10); store.put(1,id,0,part(new byte[10]));
        assertThrows(ServiceException.class, () -> store.complete(1,id));
        try (java.util.stream.Stream<Path> files = Files.walk(root.resolve("public"))) { assertEquals(1,files.count()); }
        MultipartFile liar=part(new byte[20]); when(liar.getSize()).thenReturn(10L);
        assertThrows(ServiceException.class, () -> store.put(1,id,0,liar));
        assertFalse(Files.exists(root.resolve("private").resolve(id).resolve("chunk.pending")));
    }
    @Test void checksLimitAtStartAndExpiresAbandonedPrivateFiles() throws Exception {
        assertThrows(ServiceException.class, () -> store.start(1,"ok.mp4",VideoFileValidator.getMaxSize()+1));
        assertThrows(ServiceException.class, () -> store.start(1,"ok.mp4",0));
        assertThrows(ServiceException.class, () -> store.start(1,"../ok.mp4",10));
        assertThrows(ServiceException.class, () -> store.start(1,"ok.mov",10));
        String id = store.start(1,"ok.mp4",VideoFileValidator.getMaxSize());
        store.start(1,"two.mp4",10); store.start(1,"three.mp4",10);
        assertThrows(ServiceException.class, () -> store.start(1,"four.mp4",10));
        Files.setLastModifiedTime(root.resolve("private").resolve(id).resolve("session.properties"),FileTime.fromMillis(0));
        store.cleanup(); assertFalse(Files.exists(root.resolve("private").resolve(id)));
        assertNotNull(store.start(1,"four.mp4",10));
    }
    @Test void assemblesMultipleChunksInOrderIncludingShortLastChunk() throws Exception {
        byte[] prefix=video(); ByteArrayOutputStream b=new ByteArrayOutputStream(); b.write(prefix);
        DataOutputStream d=new DataOutputStream(b); d.writeInt(VideoChunkStore.CHUNK_SIZE+51-prefix.length); d.writeBytes("free");
        b.write(new byte[VideoChunkStore.CHUNK_SIZE+51-b.size()]); byte[] data=b.toByteArray();
        String id=store.start(1,"large.mp4",data.length);
        store.put(1,id,1,part(java.util.Arrays.copyOfRange(data,VideoChunkStore.CHUNK_SIZE,data.length)));
        assertThrows(ServiceException.class, () -> store.complete(1,id));
        store.put(1,id,0,part(java.util.Arrays.copyOfRange(data,0,VideoChunkStore.CHUNK_SIZE)));
        String url=store.complete(1,id);
        assertArrayEquals(data, Files.readAllBytes(root.resolve("public").resolve(url.substring("/profile/upload/".length()))));
    }
}
