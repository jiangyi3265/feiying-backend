package com.ruoyi.feiying.service;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DuplicateKeyException;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.config.WechatAuthProperties;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.WechatIdentity;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.WechatBindingMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WechatAuthServiceTest
{
    private static final String APP_ID = "wx0123456789abcdef";
    private WechatCodeClient wechat;
    private WechatBindingMapper bindings;
    private FyMemberMapper members;
    private AppTokenService tokens;
    private WechatAuthService service;
    private FyMember member;

    @BeforeEach
    void setUp()
    {
        wechat = mock(WechatCodeClient.class);
        bindings = mock(WechatBindingMapper.class);
        members = mock(FyMemberMapper.class);
        tokens = mock(AppTokenService.class);
        service = new WechatAuthService(new WechatAuthProperties(true, APP_ID, "test-only-secret"), wechat, bindings, members, tokens, new MemberIdentityService(java.util.Base64.getEncoder().encodeToString(new byte[32])));
        member = new FyMember(); member.setMemberId(10L); member.setStatus("0");
        when(members.selectFyMemberByMemberId(10L)).thenReturn(member);
        when(wechat.exchange("fresh-code")).thenReturn(new WechatIdentity("wechat-id", "union-id"));
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(null);
        when(tokens.createToken(10L)).thenReturn("member-token");
    }

    @Test
    void firstWechatLoginCreatesMemberWithoutPhoneAndBindsIt()
    {
        ArgumentCaptor<FyMember> created = ArgumentCaptor.forClass(FyMember.class);
        when(members.insertFyMember(created.capture())).thenAnswer(invocation -> {
            // 模拟 useGeneratedKeys 回填主键
            invocation.getArgument(0, FyMember.class).setMemberId(10L);
            return 1;
        });

        Map<String, Object> result = service.login("fresh-code", registration());

        assertEquals("member-token", result.get("token"));
        assertSame(member, result.get("member"));
        // 手机号必须是 NULL 而不是空串，否则第二个微信会员会撞 uk_member_phone
        assertNull(created.getValue().getPhone());
        assertEquals("寰球会员", created.getValue().getNickName());
        assertEquals("0", created.getValue().getStatus());
        verify(bindings).insert(10L, APP_ID, "wechat-id", "union-id");
        verify(tokens).createToken(10L);
    }

    @Test
    void concurrentFirstLoginRollsBackInsteadOfLeavingMemberWithoutBinding()
    {
        when(members.insertFyMember(any())).thenAnswer(invocation -> {
            invocation.getArgument(0, FyMember.class).setMemberId(10L);
            return 1;
        });
        when(bindings.insert(10L, APP_ID, "wechat-id", "union-id"))
                .thenThrow(new DuplicateKeyException("private database detail"));

        ServiceException error = assertThrows(ServiceException.class, () -> service.login("fresh-code", registration()));

        assertEquals(409, error.getCode());
        assertFalse(error.getMessage().contains("database"));
        verifyNoInteractions(tokens);
    }

    @Test
    void unboundWechatNeverJoinsAnExistingMembership()
    {
        when(members.insertFyMember(any())).thenAnswer(invocation -> {
            invocation.getArgument(0, FyMember.class).setMemberId(10L);
            return 1;
        });
        service.login("fresh-code", registration());
        // 建号走的是新主键，不会把这个微信并到既有会员上
        verify(bindings, never()).insert(eq(20L), anyString(), anyString(), any());
        verify(bindings).insert(10L, APP_ID, "wechat-id", "union-id");
    }

    @Test
    void boundLoginLocksAndChecksMemberBeforeIssuingToken()
    {
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(10L);
        Map<String, Object> result = service.login("fresh-code");
        assertEquals("member-token", result.get("token"));
        assertSame(member, result.get("member"));
        InOrder order = inOrder(members, tokens);
        order.verify(members).lockMember(10L);
        order.verify(members).selectFyMemberByMemberId(10L);
        order.verify(tokens).createToken(10L);
    }

    @Test
    void disabledMemberCannotLogin()
    {
        member.setStatus("1");
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(10L);
        assertEquals(403, assertThrows(ServiceException.class, () -> service.login("fresh-code")).getCode());
        verifyNoInteractions(tokens);
    }

    @Test
    void deletedMemberCannotLogin()
    {
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(99L);
        assertEquals(401, assertThrows(ServiceException.class, () -> service.login("fresh-code")).getCode());
        verifyNoInteractions(tokens);
    }

    @Test
    void authenticatedMemberCanExplicitlyBind()
    {
        assertEquals(true, service.bind(10L, "fresh-code").get("bound"));
        verify(bindings).insert(10L, APP_ID, "wechat-id", "union-id");
        verifyNoInteractions(tokens);
    }

    @Test
    void repeatBindingWithFreshCodeIsIdempotent()
    {
        when(bindings.wechatForMember(APP_ID, 10L)).thenReturn("wechat-id");
        assertEquals(true, service.bind(10L, "fresh-code").get("bound"));
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void anotherWechatCannotReplaceExistingBinding()
    {
        when(bindings.wechatForMember(APP_ID, 10L)).thenReturn("other-wechat");
        assertEquals(409, assertThrows(ServiceException.class, () -> service.bind(10L, "fresh-code")).getCode());
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void wechatOwnedByAnotherMemberCannotBeClaimed()
    {
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(20L);
        assertEquals(409, assertThrows(ServiceException.class, () -> service.bind(10L, "fresh-code")).getCode());
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void concurrentUniqueConstraintViolationReturnsSafeConflict()
    {
        when(bindings.insert(10L, APP_ID, "wechat-id", "union-id")).thenThrow(new DuplicateKeyException("private database detail"));
        ServiceException error = assertThrows(ServiceException.class, () -> service.bind(10L, "fresh-code"));
        assertEquals(409, error.getCode());
        assertFalse(error.getMessage().contains("database"));
    }

    @Test
    void disableDuringWechatRequestIsRecheckedUnderMemberLock()
    {
        FyMember disabled = new FyMember(); disabled.setStatus("1");
        when(members.selectFyMemberByMemberId(10L)).thenReturn(member, disabled);
        assertEquals(403, assertThrows(ServiceException.class, () -> service.bind(10L, "fresh-code")).getCode());
        verify(members).lockMember(10L);
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void anonymousAndDisabledMembershipCannotBind()
    {
        assertEquals(401, assertThrows(ServiceException.class, () -> service.bind(null, "fresh-code")).getCode());
        member.setStatus("1");
        assertEquals(403, assertThrows(ServiceException.class, () -> service.bind(10L, "fresh-code")).getCode());
        verifyNoInteractions(wechat, bindings);
    }

    @Test
    void disabledIntegrationNeedsNoBindingTableAndCannotIssueToken()
    {
        service = new WechatAuthService(new WechatAuthProperties(false, "", ""), wechat, bindings, members, tokens, new MemberIdentityService(""));
        assertEquals(false, service.bindingStatus(10L).get("bound"));
        assertEquals(503, assertThrows(ServiceException.class, () -> service.login("fresh-code")).getCode());
        verifyNoInteractions(wechat, bindings, tokens);
    }

    static com.ruoyi.feiying.domain.dto.MemberIdentityRequest registration() {
        com.ruoyi.feiying.domain.dto.MemberIdentityRequest value = new com.ruoyi.feiying.domain.dto.MemberIdentityRequest();
        String first = "11010120000101001"; int[] weights = {7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2}; int sum=0;
        for (int i=0;i<17;i++) sum+=(first.charAt(i)-'0')*weights[i];
        value.setRealName("测试会员"); value.setIdCard(first+"10X98765432".charAt(sum%11)); value.setIdentityConfirmed(true);
        return value;
    }

    @Test void publishedClientWithoutIdentityCanJoinAndCompleteProfileLater() {
        ArgumentCaptor<FyMember> created = ArgumentCaptor.forClass(FyMember.class);
        when(members.insertFyMember(created.capture())).thenAnswer(invocation -> {
            invocation.getArgument(0, FyMember.class).setMemberId(10L);
            return 1;
        });
        Map<String,Object> result = service.login("fresh-code", new com.ruoyi.feiying.domain.dto.WechatCodeRequest());
        assertEquals("member-token", result.get("token"));
        assertNull(created.getValue().getRealName());
        assertNull(created.getValue().getIdCardCipher());
        assertNull(created.getValue().getIdentityConsentTime());
        verify(bindings).insert(10L, APP_ID, "wechat-id", "union-id");
        verify(tokens).createToken(10L);
    }

    @Test void optionalIdentityStillRequiresConsent() {
        com.ruoyi.feiying.domain.dto.MemberIdentityRequest request = registration();
        request.setIdentityConfirmed(false);
        assertThrows(ServiceException.class, () -> service.login("fresh-code", request));
        verify(members, never()).insertFyMember(any());
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
        verifyNoInteractions(tokens);
    }

    @Test void optionalIdentityStillRejectsInvalidNumbers() {
        com.ruoyi.feiying.domain.dto.MemberIdentityRequest request = registration();
        request.setIdCard("123");
        assertThrows(ServiceException.class, () -> service.login("fresh-code", request));
        verify(members, never()).insertFyMember(any());
        verify(bindings, never()).insert(anyLong(), anyString(), anyString(), any());
        verifyNoInteractions(tokens);
    }

    @Test void existingWechatLoginDoesNotReplaceSavedIdentity() {
        when(bindings.memberForWechat(APP_ID, "wechat-id")).thenReturn(10L);
        service.login("fresh-code", registration());
        verify(members, never()).insertFyMember(any());
        verify(members, never()).updateFyMember(any());
        verify(tokens).createToken(10L);
    }
}
