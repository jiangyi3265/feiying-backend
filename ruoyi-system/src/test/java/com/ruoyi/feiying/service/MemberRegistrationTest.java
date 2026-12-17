package com.ruoyi.feiying.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.Base64;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.dto.MemberIdentityRequest;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl;
import com.ruoyi.feiying.service.impl.FyMemberServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class MemberRegistrationTest {
    MemberIdentityService identity = new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32]));
    FyMemberMapper members = mock(FyMemberMapper.class);
    PasswordEncoder encoder = mock(PasswordEncoder.class);
    AppTokenService tokens = mock(AppTokenService.class);

    FeiyingAppServiceImpl app() {
        FeiyingAppServiceImpl service = new FeiyingAppServiceImpl();
        ReflectionTestUtils.setField(service,"memberMapper",members);
        ReflectionTestUtils.setField(service,"memberIdentity",identity);
        ReflectionTestUtils.setField(service,"passwordEncoder",encoder);
        ReflectionTestUtils.setField(service,"appTokenService",tokens);
        when(encoder.encode(any())).thenReturn("test-hash");
        return service;
    }
    @Test void phoneRegistrationCannotBypassRequiredIdentityOrConsent() {
        FeiyingAppServiceImpl service=app();
        assertEquals(428,assertThrows(ServiceException.class,()->service.register("13800000001","test-password","会员",null)).getCode());
        MemberIdentityRequest request=WechatAuthServiceTest.registration();request.setIdentityConfirmed(false);
        assertThrows(ServiceException.class,()->service.register("13800000001","test-password","会员",request));
        request.setIdentityConfirmed(true);request.setIdCard("123456789012345678");
        assertThrows(ServiceException.class,()->service.register("13800000001","test-password","会员",request));
        verify(members,never()).insertFyMember(any());verifyNoInteractions(tokens);
    }
    @Test void phoneRegistrationSavesSearchableNameAndEncryptedIdentity() {
        FeiyingAppServiceImpl service=app();
        when(members.insertFyMember(any())).thenAnswer(i->{i.getArgument(0,FyMember.class).setMemberId(45L);return 1;});
        when(tokens.createToken(45L)).thenReturn("test-token");
        MemberIdentityRequest request=WechatAuthServiceTest.registration();request.setRealName("  康测试  ");
        assertEquals("test-token",service.register("13800000001","test-password","昵称",request).get("token"));
        ArgumentCaptor<FyMember> saved=ArgumentCaptor.forClass(FyMember.class);verify(members).insertFyMember(saved.capture());
        assertEquals("康测试",saved.getValue().getRealName());
        assertEquals("昵称",saved.getValue().getNickName());
        assertEquals(request.getIdCard(),identity.decrypt(saved.getValue().getIdCardCipher()));
        assertNull(saved.getValue().getIdCard());assertNotNull(saved.getValue().getIdentityConsentTime());
    }
    @Test void administrativeCreationRequiresIdentityAtServiceBoundary() {
        FyMemberServiceImpl service=new FyMemberServiceImpl();
        ReflectionTestUtils.setField(service,"businessValidator",mock(BusinessValidator.class));
        ReflectionTestUtils.setField(service,"identity",identity);
        ReflectionTestUtils.setField(service,"fyMemberMapper",members);
        ReflectionTestUtils.setField(service,"passwordEncoder",encoder);
        FyMember missing=new FyMember();missing.setPhone("13800000001");missing.setPassword("test-password");
        assertEquals(428,assertThrows(ServiceException.class,()->service.insertFyMember(missing)).getCode());
        verify(members,never()).insertFyMember(any());
        FyMember complete=WechatAuthServiceTest.registration().toMember();complete.setPassword("test-password");
        service.insertFyMember(complete);
        verify(members).insertFyMember(complete);assertNotNull(complete.getIdCardCipher());assertNull(complete.getIdCard());
    }
}
