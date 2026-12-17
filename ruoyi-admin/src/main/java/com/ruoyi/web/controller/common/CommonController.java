package com.ruoyi.web.controller.common;

import java.util.ArrayList;
import java.util.List;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.InvalidPathException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.common.utils.file.MimeTypeUtils;
import com.ruoyi.framework.config.ServerConfig;

/**
 * 通用请求处理
 * 
 * @author ruoyi
 */
@RestController
@RequestMapping("/common")
public class CommonController
{
    private static final Logger log = LoggerFactory.getLogger(CommonController.class);

    @Autowired
    private ServerConfig serverConfig;

    private static final String FILE_DELIMITER = ",";

    /**
     * 通用下载请求
     * 
     * @param fileName 文件名称
     * @param delete 是否删除
     */
    @GetMapping("/download")
    public void fileDownload(String fileName, Boolean delete, HttpServletResponse response, HttpServletRequest request) throws IOException
    {
        Path file = resolveDownload(RuoYiConfig.getDownloadPath(), fileName);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        FileUtils.setAttachmentResponseHeader(response, file.getFileName().toString());
        Files.copy(file, response.getOutputStream());
        if (Boolean.TRUE.equals(delete)) Files.deleteIfExists(file);
    }

    /**
     * 通用上传请求（单个）
     */
    @PostMapping("/upload")
    public AjaxResult uploadFile(MultipartFile file) throws Exception
    {
        try
        {
            // 上传文件路径
            String filePath = RuoYiConfig.getUploadPath();
            // 上传并返回新文件名称
            String fileName = FileUploadUtils.upload(filePath, file, MimeTypeUtils.IMAGE_EXTENSION);
            String url = serverConfig.getUrl() + fileName;
            AjaxResult ajax = AjaxResult.success();
            ajax.put("url", url);
            ajax.put("fileName", fileName);
            ajax.put("newFileName", FileUtils.getName(fileName));
            ajax.put("originalFilename", file.getOriginalFilename());
            return ajax;
        }
        catch (Exception e)
        {
            throw new ServiceException(e.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * 通用上传请求（多个）
     */
    @PostMapping("/uploads")
    public AjaxResult uploadFiles(List<MultipartFile> files) throws Exception
    {
        try
        {
            if (files == null || files.isEmpty() || files.size() > 10)
                throw new ServiceException("请选择1至10张图片", HttpStatus.BAD_REQUEST);
            for (MultipartFile file : files)
            {
                FileUploadUtils.assertAllowed(file, MimeTypeUtils.IMAGE_EXTENSION);
                FileUploadUtils.validateImage(file);
            }
            // 上传文件路径
            String filePath = RuoYiConfig.getUploadPath();
            List<String> urls = new ArrayList<String>();
            List<String> fileNames = new ArrayList<String>();
            List<String> newFileNames = new ArrayList<String>();
            List<String> originalFilenames = new ArrayList<String>();
            for (MultipartFile file : files)
            {
                // 上传并返回新文件名称
                String fileName = FileUploadUtils.upload(filePath, file, MimeTypeUtils.IMAGE_EXTENSION);
                String url = serverConfig.getUrl() + fileName;
                urls.add(url);
                fileNames.add(fileName);
                newFileNames.add(FileUtils.getName(fileName));
                originalFilenames.add(file.getOriginalFilename());
            }
            AjaxResult ajax = AjaxResult.success();
            ajax.put("urls", StringUtils.join(urls, FILE_DELIMITER));
            ajax.put("fileNames", StringUtils.join(fileNames, FILE_DELIMITER));
            ajax.put("newFileNames", StringUtils.join(newFileNames, FILE_DELIMITER));
            ajax.put("originalFilenames", StringUtils.join(originalFilenames, FILE_DELIMITER));
            return ajax;
        }
        catch (Exception e)
        {
            throw new ServiceException(e.getMessage(), HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * 本地资源通用下载
     */
    @GetMapping("/download/resource")
    public void resourceDownload(String resource, HttpServletRequest request, HttpServletResponse response)
            throws Exception
    {
        if (resource == null || !resource.startsWith("/profile/"))
            throw new ServiceException("资源路径不合法", 400);
        Path file = resolveDownload(RuoYiConfig.getProfile(), resource.substring("/profile/".length()));
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        FileUtils.setAttachmentResponseHeader(response, file.getFileName().toString());
        Files.copy(file, response.getOutputStream());
    }

    /** 活动/种草视频单独上传，图片入口保持原有类型及5MB限制。 */
    @org.springframework.security.access.prepost.PreAuthorize("@ss.hasAnyPermi('feiying:activity:add,feiying:activity:edit,feiying:story:add,feiying:story:edit')")
    @PostMapping("/upload/video")
    public AjaxResult uploadVideo(MultipartFile file) throws Exception
    {
        com.ruoyi.common.utils.file.VideoFileValidator.validate(file);
        String fileName = FileUploadUtils.upload(RuoYiConfig.getUploadPath(), file, new String[] { "mp4" }, true,
                com.ruoyi.common.utils.file.VideoFileValidator.getMaxSize());
        AjaxResult result = AjaxResult.success();
        result.put("fileName", fileName);
        result.put("url", serverConfig.getUrl() + fileName);
        return result;
    }

    private Path resolveDownload(String directory, String relative) throws IOException
    {
        if (StringUtils.isBlank(relative) || relative.contains(":") || !FileUtils.checkAllowDownload(relative))
            throw new ServiceException("文件路径或格式不合法", 400);
        Path root = Paths.get(directory).toAbsolutePath().normalize();
        Path file;
        try
        {
            file = root.resolve(relative).normalize();
        }
        catch (InvalidPathException ex)
        {
            throw new ServiceException("文件路径不合法", 400);
        }
        if (!file.startsWith(root)) throw new ServiceException("文件路径不合法", 400);
        if (!Files.isRegularFile(file)) throw new ServiceException("下载文件不存在", 404);
        if (!file.toRealPath().startsWith(root.toRealPath())) throw new ServiceException("文件路径不合法", 400);
        return file;
    }
}
