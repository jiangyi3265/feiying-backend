package com.ruoyi.web.controller.common;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.file.VideoChunkStore;

@RestController
@RequestMapping("/common/upload/video/chunks")
public class VideoUploadController {
    private VideoChunkStore store;
    // Constructor dependency ensures @ConfigurationProperties is bound before using its static paths.
    public VideoUploadController(RuoYiConfig config) throws IOException {
        Path profile = Paths.get(RuoYiConfig.getProfile()).toAbsolutePath().normalize();
        store = new VideoChunkStore(profile.resolveSibling("private").resolve("video-upload-staging"), Paths.get(RuoYiConfig.getUploadPath()));
    }
    @PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit,feiying:story:add,feiying:story:edit')")
    @PostMapping("/start") public AjaxResult start(@RequestParam String name, @RequestParam long size) throws IOException {
        AjaxResult result = AjaxResult.success();
        result.put("uploadId", store.start(SecurityUtils.getUserId(), name, size));
        result.put("chunkSize", VideoChunkStore.CHUNK_SIZE);
        return result;
    }
    @PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit,feiying:story:add,feiying:story:edit')")
    @PostMapping("/part") public AjaxResult part(@RequestParam String uploadId, @RequestParam int index, @RequestParam MultipartFile file) throws IOException {
        store.put(SecurityUtils.getUserId(), uploadId, index, file); return AjaxResult.success();
    }
    @PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit,feiying:story:add,feiying:story:edit')")
    @PostMapping("/complete") public AjaxResult complete(@RequestParam String uploadId) throws IOException {
        AjaxResult result = AjaxResult.success();
        result.put("fileName", store.complete(SecurityUtils.getUserId(), uploadId)); return result;
    }
    @PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit,feiying:story:add,feiying:story:edit')")
    @PostMapping("/cancel") public AjaxResult cancel(@RequestParam String uploadId) throws IOException {
        store.cancel(SecurityUtils.getUserId(), uploadId); return AjaxResult.success();
    }
    // This application has scheduling enabled; abandoned private chunks expire after one day.
    @Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
    public void cleanup() throws IOException { store.cleanup(); }
}
