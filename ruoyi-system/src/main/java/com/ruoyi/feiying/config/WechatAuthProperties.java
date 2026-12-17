package com.ruoyi.feiying.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Server-only credentials. Never serialize this object or log its contents. */
@Component
public class WechatAuthProperties
{
    private final boolean enabled;
    private final String appId;
    private final String appSecret;

    public WechatAuthProperties(
            @Value("${FEIYING_WECHAT_ENABLED:false}") boolean enabled,
            @Value("${FEIYING_WECHAT_APP_ID:}") String appId,
            @Value("${FEIYING_WECHAT_APP_SECRET:}") String appSecret)
    {
        this.enabled = enabled;
        this.appId = appId == null ? "" : appId.trim();
        this.appSecret = appSecret == null ? "" : appSecret.trim();
        if (enabled && (!this.appId.matches("wx[0-9a-f]{16}") || this.appSecret.isEmpty()))
            throw new IllegalStateException("启用微信登录前须配置有效的服务端 AppID 和 AppSecret");
    }

    public boolean isEnabled() { return enabled; }
    public String getAppId() { return appId; }
    public String getAppSecret() { return appSecret; }
}
