package com.ruoyi.feiying.service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.config.WechatAuthProperties;
import com.ruoyi.feiying.domain.WechatIdentity;

@Component
public class WechatCodeClient
{
    private final WechatAuthProperties config;
    private final RestTemplate http;
    private final ObjectMapper json = new ObjectMapper();

    @Autowired
    public WechatCodeClient(WechatAuthProperties config)
    {
        this(config, new RestTemplate(requestFactory()));
    }

    WechatCodeClient(WechatAuthProperties config, RestTemplate http)
    {
        this.config = config;
        this.http = http;
    }

    private static SimpleClientHttpRequestFactory requestFactory()
    {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory()
        {
            @Override
            protected void prepareConnection(HttpURLConnection connection, String method) throws IOException
            {
                super.prepareConnection(connection, method);
                connection.setInstanceFollowRedirects(false);
            }
        };
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return factory;
    }

    public WechatIdentity exchange(String code)
    {
        if (!config.isEnabled()) throw new ServiceException("微信登录暂未开通，请稍后再试", 503);
        if (code == null || code.trim().isEmpty() || code.length() > 128)
            throw new ServiceException("请重新获取微信登录凭证", 400);
        // Fixed trusted host. Do not log this URI, upstream body, or exception: they can contain secrets.
        URI uri = UriComponentsBuilder.fromHttpUrl("https://api.weixin.qq.com/sns/jscode2session")
                .queryParam("appid", config.getAppId()).queryParam("secret", config.getAppSecret())
                .queryParam("js_code", code).queryParam("grant_type", "authorization_code")
                .build().encode().toUri();
        JsonNode result;
        try
        {
            String body = http.getForObject(uri, String.class);
            if (body == null || body.length() > 16384) throw new IOException();
            result = json.readTree(body);
        }
        catch (RestClientException | IOException error)
        {
            throw new ServiceException("微信服务暂时不可用，请稍后重试", 502);
        }
        if (result == null || !result.isObject()) throw new ServiceException("微信服务返回异常，请稍后重试", 502);
        int errorCode = result.path("errcode").asInt(0);
        if (errorCode == 40029 || errorCode == 40163 || errorCode == 40226)
            throw new ServiceException("微信登录凭证已失效，请重新尝试", 400);
        if (errorCode != 0) throw new ServiceException("微信登录暂时不可用，请稍后重试", 502);
        String openId = result.path("openid").asText("");
        String unionId = result.path("unionid").asText("");
        if (!openId.matches("[A-Za-z0-9_-]{1,128}")
                || (!unionId.isEmpty() && !unionId.matches("[A-Za-z0-9_-]{1,128}")))
            throw new ServiceException("微信服务返回异常，请稍后重试", 502);
        return new WechatIdentity(openId, unionId.isEmpty() ? null : unionId);
    }
}
