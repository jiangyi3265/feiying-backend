package com.ruoyi.feiying.service;

import java.net.URI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.config.WechatAuthProperties;
import com.ruoyi.feiying.domain.WechatIdentity;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WechatCodeClientTest
{
    private RestTemplate http;
    private WechatCodeClient client;

    @BeforeEach
    void setUp()
    {
        http = mock(RestTemplate.class);
        client = new WechatCodeClient(new WechatAuthProperties(true, "wx0123456789abcdef", "test-only-secret"), http);
    }

    @Test
    void returnsOnlyIdentityFromValidOfficialResponse()
    {
        when(http.getForObject(any(URI.class), eq(String.class)))
                .thenReturn("{\"openid\":\"open-id\",\"unionid\":\"union-id\",\"session_key\":\"never-retain\"}");
        WechatIdentity identity = client.exchange("fresh-code");
        assertEquals("open-id", identity.getOpenId());
        assertEquals("union-id", identity.getUnionId());
    }

    @Test
    void absentUnionIdIsSupported()
    {
        when(http.getForObject(any(URI.class), eq(String.class))).thenReturn("{\"openid\":\"open-id\"}");
        assertNull(client.exchange("fresh-code").getUnionId());
    }

    @Test
    void invalidOrConsumedCodeCannotAuthenticate()
    {
        for (int code : new int[] { 40029, 40163 })
        {
            when(http.getForObject(any(URI.class), eq(String.class))).thenReturn("{\"errcode\":" + code + "}");
            assertEquals(400, assertThrows(ServiceException.class, () -> client.exchange("old-code")).getCode());
        }
    }

    @Test
    void upstreamErrorAndTransportExceptionNeverExposeCredentials()
    {
        when(http.getForObject(any(URI.class), eq(String.class)))
                .thenReturn("{\"errcode\":40013,\"errmsg\":\"test-only-secret\"}");
        ServiceException apiError = assertThrows(ServiceException.class, () -> client.exchange("fresh-code"));
        assertEquals(502, apiError.getCode());
        assertFalse(apiError.getMessage().contains("test-only-secret"));
        when(http.getForObject(any(URI.class), eq(String.class)))
                .thenThrow(new RestClientException("URI with test-only-secret"));
        ServiceException networkError = assertThrows(ServiceException.class, () -> client.exchange("fresh-code"));
        assertFalse(networkError.getMessage().contains("test-only-secret"));
        assertNull(networkError.getCause());
    }

    @Test
    void malformedResponsesCannotAuthenticate()
    {
        for (String body : new String[] { "not-json", "null", "[]", "{}", "{\"openid\":\"bad id\"}" })
        {
            when(http.getForObject(any(URI.class), eq(String.class))).thenReturn(body);
            assertEquals(502, assertThrows(ServiceException.class, () -> client.exchange("fresh-code")).getCode());
        }
    }

    @Test
    void disabledConfigurationAndInvalidCodesNeverCallWechat()
    {
        assertThrows(ServiceException.class, () -> client.exchange(" "));
        assertThrows(ServiceException.class, () -> client.exchange(String.join("", java.util.Collections.nCopies(129, "x"))));
        client = new WechatCodeClient(new WechatAuthProperties(false, "", ""), http);
        assertEquals(503, assertThrows(ServiceException.class, () -> client.exchange("fresh-code")).getCode());
        verifyNoInteractions(http);
    }

    @Test
    void enablingIntegrationWithoutServerCredentialsFailsAtStartup()
    {
        assertThrows(IllegalStateException.class, () -> new WechatAuthProperties(true, "wx0123456789abcdef", ""));
        assertThrows(IllegalStateException.class, () -> new WechatAuthProperties(true, "invalid-app-id", "test-only-secret"));
    }
}
