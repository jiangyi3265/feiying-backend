package com.ruoyi.feiying.service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ServletUtils;
import com.ruoyi.common.utils.StringUtils;

/**
 * 用户端会员令牌服务
 *
 * 用户端与管理后台共用一套服务，但账号体系相互独立：
 * 后台用 Sa 的 JWT（Authorization），用户端用这里签发的短令牌（X-App-Token）。
 *
 * @author feiying
 */
@Component
public class AppTokenService
{
    /** 用户端令牌请求头 */
    public static final String HEADER = "X-App-Token";

    private static final String CACHE_PREFIX = "feiying:app:token:";

    private static final String VERSION_PREFIX = "feiying:app:token-version:";

    private static final String LOGIN_FAILURE_PREFIX = "feiying:app:login-fail:";

    private static final int MAX_LOGIN_FAILURES = 5;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private com.ruoyi.feiying.mapper.FyMemberMapper members;

    /** 令牌有效期（天） */
    @org.springframework.beans.factory.annotation.Value("${feiying.app.tokenExpireDays:7}")
    private Integer tokenExpireDays;

    /**
     * 为会员签发令牌
     */
    public String createToken(Long memberId)
    {
        Long version = members.credentialVersion(memberId);
        if (version == null) throw new ServiceException("账号不可用，请重新登录", HttpStatus.UNAUTHORIZED);
        String token = UUID.randomUUID().toString().replace("-", "");
        // Keep the original member-ID cache format compatible with the previous release.
        redisCache.setCacheObject(VERSION_PREFIX + token, version, tokenExpireDays * 24 * 60, TimeUnit.MINUTES);
        redisCache.setCacheObject(CACHE_PREFIX + token, memberId, tokenExpireDays * 24 * 60, TimeUnit.MINUTES);
        return token;
    }

    /**
     * 解析令牌对应的会员ID，令牌无效时返回 null
     */
    public Long resolve(String token)
    {
        if (StringUtils.isEmpty(token))
        {
            return null;
        }
        Object cached = redisCache.getCacheObject(CACHE_PREFIX + token);
        if (cached == null)
        {
            return null;
        }
        // Legacy numeric sessions remain valid until that member's first password reset.
        try
        {
            Long memberId = Long.valueOf(cached.toString());
            Object issued = redisCache.getCacheObject(VERSION_PREFIX + token);
            long issuedVersion = issued == null ? 0L : Long.parseLong(issued.toString());
            Long currentVersion = members.credentialVersion(memberId);
            if (currentVersion != null && currentVersion == issuedVersion) return memberId;
        }
        catch (NumberFormatException ignored) { /* Invalid cached sessions fail closed. */ }
        removeToken(token);
        return null;
    }

    /**
     * 注销令牌
     */
    public void removeToken(String token)
    {
        if (StringUtils.isNotEmpty(token))
        {
            redisCache.deleteObject(CACHE_PREFIX + token);
            redisCache.deleteObject(VERSION_PREFIX + token);
        }
    }

    /** 登录前检查十分钟窗口内的失败次数。 */
    public void assertLoginAllowed(String phone)
    {
        Integer attempts = redisCache.getCacheObject(LOGIN_FAILURE_PREFIX + phone);
        if (attempts != null && attempts >= MAX_LOGIN_FAILURES)
        {
            throw new ServiceException("尝试次数过多，请10分钟后再试", 429);
        }
    }

    /** 原子累计失败次数并设置窗口。 */
    public void recordLoginFailure(String phone)
    {
        String key = LOGIN_FAILURE_PREFIX + phone;
        Long attempts = redisCache.redisTemplate.opsForValue().increment(key);
        if (attempts != null && attempts == 1L)
        {
            redisCache.expire(key, 10, TimeUnit.MINUTES);
        }
    }

    public void clearLoginFailures(String phone)
    {
        redisCache.deleteObject(LOGIN_FAILURE_PREFIX + phone);
    }

    /**
     * 取当前请求的会员ID。
     *
     * 私有接口必须携带有效令牌，禁止回落到共享演示会员。
     */
    public Long currentMemberId()
    {
        HttpServletRequest request = ServletUtils.getRequest();
        Long memberId = currentMemberIdOrNull();
        if (memberId == null)
        {
            throw new ServiceException("请先登录", HttpStatus.UNAUTHORIZED);
        }
        return memberId;
    }

    /** 浏览接口可匿名访问；有效令牌存在时返回会员 ID。 */
    public Long currentMemberIdOrNull()
    {
        HttpServletRequest request = ServletUtils.getRequest();
        String token = request == null ? null : request.getHeader(HEADER);
        if (StringUtils.isEmpty(token))
        {
            return null;
        }
        Long memberId = resolve(token);
        if (memberId == null)
        {
            throw new ServiceException("登录状态已失效，请重新登录", HttpStatus.UNAUTHORIZED);
        }
        return memberId;
    }
}
