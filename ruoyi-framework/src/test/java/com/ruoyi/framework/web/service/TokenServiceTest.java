package com.ruoyi.framework.web.service;

import java.util.concurrent.TimeUnit;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.core.redis.RedisCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenServiceTest
{
    private final TokenService service = new TokenService();
    private final RedisCache cache = mock(RedisCache.class);
    private final LoginUser user = new LoginUser();
    private static final long EIGHT_HOURS = TimeUnit.HOURS.toMillis(8);

    @BeforeEach
    void setup()
    {
        ReflectionTestUtils.setField(service, "expireTime", 480);
        ReflectionTestUtils.setField(service, "redisCache", cache);
        user.setToken("test-session");
    }

    @Test
    void refreshUsesEightHoursForBothSessionAndRedis()
    {
        service.refreshToken(user);
        assertEquals(EIGHT_HOURS, user.getExpireTime() - user.getLoginTime());
        verify(cache).setCacheObject("login_tokens:test-session", user, 480, TimeUnit.MINUTES);
    }

    @Test
    void existingThirtyMinuteSessionUpgradesOnNextRequest()
    {
        user.setExpireTime(System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(30));
        service.verifyToken(user);
        assertTrue(user.getExpireTime() > System.currentTimeMillis() + EIGHT_HOURS - 1000);
        verify(cache).setCacheObject("login_tokens:test-session", user, 480, TimeUnit.MINUTES);
    }

    @Test
    void activityRenewsEightHourWindowWithoutWaitingUntilLastTwentyMinutes()
    {
        user.setExpireTime(System.currentTimeMillis() + EIGHT_HOURS - TimeUnit.MINUTES.toMillis(2));
        service.verifyToken(user);
        assertEquals(EIGHT_HOURS, user.getExpireTime() - user.getLoginTime());
        verify(cache).setCacheObject("login_tokens:test-session", user, 480, TimeUnit.MINUTES);
    }

    @Test
    void requestsWithinOneMinuteDoNotRepeatedlyWriteSession()
    {
        user.setExpireTime(System.currentTimeMillis() + EIGHT_HOURS - 10000);
        service.verifyToken(user);
        verifyNoInteractions(cache);
    }
}
