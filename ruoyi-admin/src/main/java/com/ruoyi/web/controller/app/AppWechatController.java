package com.ruoyi.web.controller.app;

import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ip.IpUtils;
import com.ruoyi.feiying.domain.dto.WechatCodeRequest;
import com.ruoyi.feiying.service.AppTokenService;
import com.ruoyi.feiying.service.WechatAuthService;

@Anonymous
@RestController
@RequestMapping("/app/auth/wechat")
public class AppWechatController extends BaseController
{
    private static final DefaultRedisScript<Long> RATE_SCRIPT = new DefaultRedisScript<>(
            "local n = redis.call('INCR', KEYS[1]); if n == 1 then redis.call('EXPIRE', KEYS[1], 60) end; return n", Long.class);
    private final WechatAuthService auth;
    private final AppTokenService tokens;
    private final RedisCache redis;

    public AppWechatController(WechatAuthService auth, AppTokenService tokens, RedisCache redis)
    {
        this.auth = auth;
        this.tokens = tokens;
        this.redis = redis;
    }

    @GetMapping("/config")
    public AjaxResult config()
    {
        return success(Collections.singletonMap("enabled", auth.isEnabled()));
    }

    @GetMapping("/binding")
    public AjaxResult binding()
    {
        return success(auth.bindingStatus(tokens.currentMemberId()));
    }

    @PostMapping("/login")
    public AjaxResult login(@Valid @RequestBody WechatCodeRequest body, HttpServletRequest request)
    {
        limit(request);
        return success(auth.login(body.getCode(), body));
    }

    @PostMapping("/bind")
    public AjaxResult bind(@Valid @RequestBody WechatCodeRequest body, HttpServletRequest request)
    {
        Long memberId = tokens.currentMemberId();
        limit(request);
        return success(auth.bind(memberId, body.getCode()));
    }

    private void limit(HttpServletRequest request)
    {
        String ip = IpUtils.getIpAddr(request);
        if (ip == null || !ip.matches("[0-9A-Fa-f:., ]{1,64}")) ip = "unknown";
        Object count = redis.redisTemplate.execute(RATE_SCRIPT, Collections.singletonList("feiying:wechat:rate:" + ip));
        if (!(count instanceof Number) || ((Number) count).longValue() > 30)
            throw new ServiceException("微信登录操作过于频繁，请稍后再试", 429);
    }
}
