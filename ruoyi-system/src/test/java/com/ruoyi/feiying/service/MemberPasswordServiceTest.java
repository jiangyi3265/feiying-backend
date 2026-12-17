package com.ruoyi.feiying.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.mapper.FyMemberMapper;

class MemberPasswordServiceTest {
    FyMemberMapper members;
    AppTokenService tokens;
    BCryptPasswordEncoder encoder;
    MemberPasswordService service;
    FyMember member;
    @BeforeEach void setup() {
        members=mock(FyMemberMapper.class);tokens=mock(AppTokenService.class);encoder=new BCryptPasswordEncoder(4);
        service=new MemberPasswordService(members,encoder,tokens);
        member=new FyMember();member.setMemberId(10L);member.setPhone("13800000001");member.setStatus("0");
        when(members.selectFyMemberByMemberId(10L)).thenReturn(member);
        when(members.resetPassword(eq(10L),anyString(),anyString())).thenReturn(1);
    }
    @Test void generatedPasswordIsHashedAndOnlyReturnedOnceByResetResponse() {
        String password=service.reset(10L).get("newPassword");
        assertTrue(password.matches("[A-Za-z0-9]{16}"));
        assertTrue(password.matches(".*[A-Z].*"));assertTrue(password.matches(".*[a-z].*"));assertTrue(password.matches(".*[0-9].*"));
        ArgumentCaptor<String> hash=ArgumentCaptor.forClass(String.class);
        verify(members).resetPassword(eq(10L),hash.capture(),anyString());
        assertNotEquals(password,hash.getValue());assertTrue(encoder.matches(password,hash.getValue()));
        verify(tokens).clearLoginFailures("13800000001");
        verify(members,never()).updateFyMember(any());
    }
    @Test void successiveResetsGenerateIndependentPasswords() {
        assertNotEquals(service.reset(10L).get("newPassword"),service.reset(10L).get("newPassword"));
    }
    @Test void resetRejectsMissingDisabledAndWechatOnlyAccounts() {
        assertEquals(400,assertThrows(ServiceException.class,()->service.reset(null)).getCode());
        assertEquals(404,assertThrows(ServiceException.class,()->service.reset(99L)).getCode());
        member.setStatus("1");assertEquals(409,assertThrows(ServiceException.class,()->service.reset(10L)).getCode());
        member.setStatus("0");member.setPhone(null);assertEquals(409,assertThrows(ServiceException.class,()->service.reset(10L)).getCode());
        verify(members,never()).resetPassword(anyLong(),anyString(),anyString());verifyNoInteractions(tokens);
    }
    @Test void changedStateNeverReportsSuccess() {
        when(members.resetPassword(eq(10L),anyString(),anyString())).thenReturn(0);
        assertEquals(409,assertThrows(ServiceException.class,()->service.reset(10L)).getCode());
        verifyNoInteractions(tokens);
    }
    AppTokenService realTokens(RedisCache redis) {
        AppTokenService target=new AppTokenService();
        ReflectionTestUtils.setField(target,"redisCache",redis);ReflectionTestUtils.setField(target,"members",members);
        ReflectionTestUtils.setField(target,"tokenExpireDays",7);return target;
    }
    @Test void numericLegacySessionsSurviveDeploymentButFailAfterReset() {
        RedisCache redis=mock(RedisCache.class);AppTokenService target=realTokens(redis);
        when(redis.getCacheObject("feiying:app:token:old")).thenReturn(10L);
        when(members.credentialVersion(10L)).thenReturn(0L);
        assertEquals(10L,target.resolve("old"));
        when(members.credentialVersion(10L)).thenReturn(1L);
        assertNull(target.resolve("old"));verify(redis).deleteObject("feiying:app:token:old");
    }
    @Test void newTokensCarryVersionAndOldVersionsFail() {
        RedisCache redis=mock(RedisCache.class);AppTokenService target=realTokens(redis);
        when(members.credentialVersion(10L)).thenReturn(2L);
        String token=target.createToken(10L);
        verify(redis).setCacheObject("feiying:app:token:"+token,10L,10080,TimeUnit.MINUTES);
        verify(redis).setCacheObject("feiying:app:token-version:"+token,2L,10080,TimeUnit.MINUTES);
        when(redis.getCacheObject("feiying:app:token:"+token)).thenReturn(10L);
        when(redis.getCacheObject("feiying:app:token-version:"+token)).thenReturn(2L);
        assertEquals(10L,target.resolve(token));
        when(members.credentialVersion(10L)).thenReturn(3L);assertNull(target.resolve(token));
    }
    @Test void unavailableAccountsAndMalformedTokensAreRejected() {
        RedisCache redis=mock(RedisCache.class);AppTokenService target=realTokens(redis);
        when(members.credentialVersion(10L)).thenReturn(null);
        assertThrows(ServiceException.class,()->target.createToken(10L));
        for(String value:Arrays.asList("bad","10:","10:x","10:0:3","10:0")) {
            when(redis.getCacheObject("feiying:app:token:x")).thenReturn(value);assertNull(target.resolve("x"));
        }
        assertNull(target.resolve(null));
    }
    @Test void passwordChangedWhileLoginWaitedForLockCannotIssueNewVersionToken() {
        com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl login=new com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl();
        ReflectionTestUtils.setField(login,"memberMapper",members);
        ReflectionTestUtils.setField(login,"appTokenService",tokens);
        ReflectionTestUtils.setField(login,"passwordEncoder",encoder);
        FyMember before=new FyMember();before.setMemberId(10L);before.setPhone(member.getPhone());before.setStatus("0");
        before.setPasswordHash(encoder.encode("OldPassword9"));
        member.setPasswordHash(encoder.encode("NewPassword9"));
        when(members.selectFyMemberByPhone(member.getPhone())).thenReturn(before);
        assertThrows(ServiceException.class,()->login.login(member.getPhone(),"OldPassword9"));
        verify(members).lockMember(10L);verify(tokens,never()).createToken(anyLong());
    }
}
