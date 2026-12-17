package com.ruoyi.web.controller.app;

import java.util.Collections;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.common.utils.file.MimeTypeUtils;
import com.ruoyi.feiying.service.AppTokenService;

/**
 * 会员上传接口。
 *
 * 后台 /common/upload 需要管理员 JWT，用户端拿不到，导致头像、车辆照片只能由
 * 管理员代填地址。这里用会员令牌放行同一套图片校验与存储，客户端拿到
 * /profile/upload/... 相对路径后直接回填业务字段。
 *
 * @author feiying
 */
@Anonymous
@RestController
@RequestMapping("/app/upload")
public class AppUploadController extends BaseController
{
    /** 每个会员每分钟最多 20 次上传 */
    private static final long LIMIT_PER_MINUTE = 20L;

    private static final DefaultRedisScript<Long> RATE_SCRIPT = new DefaultRedisScript<>(
            "local n = redis.call('INCR', KEYS[1]); if n == 1 then redis.call('EXPIRE', KEYS[1], 60) end; return n",
            Long.class);

    private final AppTokenService tokens;

    private final RedisCache redis;

    public AppUploadController(AppTokenService tokens, RedisCache redis)
    {
        this.tokens = tokens;
        this.redis = redis;
    }

    /**
     * 上传单张图片，返回可直接存库的相对路径。
     *
     * @param file 图片文件，类型与尺寸由 FileUploadUtils 按内容校验
     * @return fileName 形如 /profile/upload/2026/09/14/xxx.png
     */
    @PostMapping("/image")
    public AjaxResult uploadImage(@RequestParam(value = "file", required = false) MultipartFile file)
    {
        // required=false：缺少文件时由下面返回 400，不要让 Spring 先抛成 500，
        // 也保证没有令牌的请求先拿到 401 而不是参数错误。
        Long memberId = tokens.currentMemberId();
        limit(memberId);
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("请选择要上传的图片", 400);
        }
        try
        {
            // useCustomNaming：会员上传的原始文件名不可控，统一改成 UUID 命名
            String fileName = FileUploadUtils.upload(RuoYiConfig.getUploadPath(), file,
                    MimeTypeUtils.IMAGE_EXTENSION, true);
            AjaxResult ajax = AjaxResult.success();
            ajax.put("fileName", fileName);
            return ajax;
        }
        catch (ServiceException error)
        {
            throw error;
        }
        catch (Exception error)
        {
            // 不回显底层异常内容，避免暴露服务器路径
            throw new ServiceException("图片上传失败，请换一张图片重试", 400);
        }
    }

    private void limit(Long memberId)
    {
        Object count = redis.redisTemplate.execute(RATE_SCRIPT,
                Collections.singletonList("feiying:app:upload:" + memberId));
        if (!(count instanceof Number) || ((Number) count).longValue() > LIMIT_PER_MINUTE)
        {
            throw new ServiceException("上传过于频繁，请稍后再试", 429);
        }
    }
}
