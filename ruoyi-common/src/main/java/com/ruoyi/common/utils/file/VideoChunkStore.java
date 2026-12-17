package com.ruoyi.common.utils.file;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.exception.ServiceException;

/** Private, bounded staging for authenticated video uploads. Only verified MP4s become public. */
public final class VideoChunkStore {
    public static final int CHUNK_SIZE = 8 * 1024 * 1024;
    private static final long TTL = 24 * 60 * 60 * 1000L;
    private final Path staging;
    private final Path uploads;

    public VideoChunkStore(Path staging, Path uploads) throws IOException {
        this.staging = staging.toAbsolutePath().normalize();
        this.uploads = uploads.toAbsolutePath().normalize();
        Files.createDirectories(this.staging);
        Files.createDirectories(this.uploads);
    }

    public synchronized String start(long user, String name, long size) throws IOException {
        if (user <= 0 || name == null || name.length() > 100 || name.contains("/") || name.contains("\\")
                || !name.toLowerCase(Locale.ROOT).endsWith(".mp4")) throw bad("请选择文件名不超过100字的 MP4 视频");
        if (size <= 0 || size > VideoFileValidator.getMaxSize()) throw bad("视频不能为空且不得超过1GB（1024MB）");
        cleanup();
        int own = 0, total = 0;
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(staging)) {
            for (Path dir : dirs) {
                if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) continue;
                Properties p = read(dir);
                if (p.getProperty("result") != null) continue;
                total++;
                if (Long.toString(user).equals(p.getProperty("user"))) own++;
            }
        }
        if (own >= 3 || total >= 30) throw bad("上传任务较多，请先完成正在上传的视频，或稍后重试");
        if (Files.getFileStore(staging).getUsableSpace() < size * 2 + 1024L * 1024 * 1024)
            throw bad("服务器视频存储空间不足，请联系管理员");
        String id = UUID.randomUUID().toString();
        Path dir = staging.resolve(id);
        Files.createDirectory(dir);
        Properties p = new Properties();
        p.setProperty("user", Long.toString(user)); p.setProperty("size", Long.toString(size)); p.setProperty("name", name);
        p.setProperty("destination", LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd")) + "/" + id + ".mp4");
        save(dir, p);
        return id;
    }

    public synchronized void put(long user, String id, int index, MultipartFile file) throws IOException {
        Path dir = session(user, id);
        Properties p = read(dir);
        if (p.getProperty("result") != null) throw bad("视频已经上传完成");
        long size = Long.parseLong(p.getProperty("size"));
        int count = (int) ((size + CHUNK_SIZE - 1) / CHUNK_SIZE);
        if (index < 0 || index >= count) throw bad("视频分段编号不正确");
        long expected = Math.min(CHUNK_SIZE, size - (long) index * CHUNK_SIZE);
        if (file == null || file.getSize() != expected) throw bad("视频分段大小不正确，请重新上传");
        Path pending = dir.resolve("chunk.pending");
        try (InputStream in = file.getInputStream(); OutputStream out = Files.newOutputStream(pending)) {
            byte[] buffer = new byte[64 * 1024];
            long written = 0;
            int n;
            while ((n = in.read(buffer)) != -1) {
                written += n;
                if (written > expected) throw bad("视频分段超出预期大小");
                out.write(buffer, 0, n);
            }
            if (written != expected) throw bad("视频分段不完整，请重试");
        } catch (IOException | RuntimeException e) { Files.deleteIfExists(pending); throw e; }
        Files.move(pending, dir.resolve(index + ".part"), StandardCopyOption.REPLACE_EXISTING);
        Files.setLastModifiedTime(dir.resolve("session.properties"), FileTime.fromMillis(System.currentTimeMillis()));
    }

    public synchronized String complete(long user, String id) throws IOException {
        Path dir = session(user, id);
        Properties p = read(dir);
        if (p.getProperty("result") != null) return p.getProperty("result");
        long size = Long.parseLong(p.getProperty("size"));
        int count = (int) ((size + CHUNK_SIZE - 1) / CHUNK_SIZE);
        Path destination = uploads.resolve(p.getProperty("destination")).normalize();
        if (!destination.startsWith(uploads)) throw bad("视频路径不正确");
        // A lost completion response/restart must not create a second public file.
        if (!Files.isRegularFile(destination)) {
            for (int i = 0; i < count; i++) {
                Path part = dir.resolve(i + ".part");
                long expected = Math.min(CHUNK_SIZE, size - (long) i * CHUNK_SIZE);
                if (!Files.isRegularFile(part) || Files.size(part) != expected) throw bad("视频尚未传输完整，请重试");
            }
            Path assembled = dir.resolve("assembled.mp4");
            try (OutputStream out = Files.newOutputStream(assembled)) {
                for (int i = 0; i < count; i++) Files.copy(dir.resolve(i + ".part"), out);
            }
            if (Files.size(assembled) != size) throw bad("视频大小校验失败");
            VideoFileValidator.validate(new DiskVideo(assembled, p.getProperty("name"), size));
            Files.createDirectories(destination.getParent());
            Files.move(assembled, destination);
        }
        String result = "/profile/upload/" + p.getProperty("destination");
        p.setProperty("result", result); save(dir, p);
        for (int i = 0; i < count; i++) Files.deleteIfExists(dir.resolve(i + ".part"));
        return result;
    }

    public synchronized void cancel(long user, String id) throws IOException { remove(session(user, id)); }

    public synchronized void cleanup() throws IOException {
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(staging)) {
            for (Path dir : dirs) {
                if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS) || !dir.getFileName().toString().matches("[0-9a-f-]{36}")) continue;
                Path meta = dir.resolve("session.properties");
                long modified = Files.getLastModifiedTime(Files.exists(meta) ? meta : dir).toMillis();
                if (System.currentTimeMillis() - modified > TTL) remove(dir);
            }
        }
    }

    private Path session(long user, String id) throws IOException {
        if (id == null || !id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) throw bad("上传任务不存在或已过期");
        Path dir = staging.resolve(id);
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS) || !Files.isRegularFile(dir.resolve("session.properties")))
            throw bad("上传任务不存在或已过期，请重新选择视频");
        if (System.currentTimeMillis() - Files.getLastModifiedTime(dir.resolve("session.properties")).toMillis() > TTL)
            throw bad("上传任务已过期，请重新选择视频");
        if (!Long.toString(user).equals(read(dir).getProperty("user"))) throw new ServiceException("无权操作此上传任务", 403);
        return dir;
    }
    private Properties read(Path dir) throws IOException {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(dir.resolve("session.properties"))) { p.load(in); }
        return p;
    }
    private void save(Path dir, Properties p) throws IOException {
        Path pending = dir.resolve("session.pending");
        try (OutputStream out = Files.newOutputStream(pending)) { p.store(out, "Video upload session"); }
        Files.move(pending, dir.resolve("session.properties"), StandardCopyOption.REPLACE_EXISTING);
    }
    private void remove(Path dir) throws IOException {
        // Never follow links and never delete public, completed media here.
        try (Stream<Path> paths = Files.walk(dir)) {
            for (Path path : (Iterable<Path>) paths.sorted(Comparator.reverseOrder())::iterator) Files.deleteIfExists(path);
        }
    }
    private ServiceException bad(String message) { return new ServiceException(message, 400); }
    private static final class DiskVideo implements MultipartFile {
        private final Path path; private final String name; private final long size;
        DiskVideo(Path path, String name, long size) { this.path=path; this.name=name; this.size=size; }
        public String getName() { return "file"; }
        public String getOriginalFilename() { return name; }
        public String getContentType() { return "video/mp4"; }
        public boolean isEmpty() { return size == 0; }
        public long getSize() { return size; }
        public byte[] getBytes() { throw new UnsupportedOperationException("Use streaming video access"); }
        public InputStream getInputStream() throws IOException { return Files.newInputStream(path); }
        public void transferTo(File file) throws IOException { Files.copy(path, file.toPath()); }
    }
}
