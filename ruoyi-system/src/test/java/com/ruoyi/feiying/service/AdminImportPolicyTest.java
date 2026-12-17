package com.ruoyi.feiying.service;

import java.util.Collections;
import javax.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.mapper.SysUserMapper;
import com.ruoyi.system.service.ISysConfigService;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.impl.SysUserServiceImpl;

class AdminImportPolicyTest
{
    SysUserMapper mapper;
    ISysConfigService config;
    SysUserServiceImpl service;
    @BeforeEach void setup() throws Exception {
        service = new SysUserServiceImpl(); mapper = mock(SysUserMapper.class); config = mock(ISysConfigService.class);
        inject("userMapper", mapper); inject("configService", config);
        inject("deptService", mock(ISysDeptService.class)); inject("validator", mock(Validator.class));
    }
    void inject(String name, Object value) throws Exception {
        java.lang.reflect.Field field = SysUserServiceImpl.class.getDeclaredField(name); field.setAccessible(true); field.set(service, value);
    }
    SysUser user() { SysUser user = new SysUser(); user.setUserName("qa-import"); user.setNickName("验收"); return user; }
    @Test void invalidConfiguredPasswordNeverCreatesAccount() {
        for (String value : new String[] { null, "", "     ", "x", "x".repeat(21) }) {
            when(config.selectConfigByKey("sys.user.initPassword")).thenReturn(value);
            assertThrows(ServiceException.class, () -> service.importUser(Collections.singletonList(user()), false, "qa"));
        }
        verify(mapper, never()).insertUser(any());
    }
    @Test void validPasswordHashedBeforeImport() {
        when(config.selectConfigByKey("sys.user.initPassword")).thenReturn("QaAudit123!");
        SysUser user = user(); service.importUser(Collections.singletonList(user), false, "qa");
        assertNotEquals("QaAudit123!", user.getPassword());
        assertTrue(SecurityUtils.matchesPassword("QaAudit123!", user.getPassword()));
        verify(mapper).insertUser(user);
    }
    @Test void emptyBatchDoesNotWrite() {
        assertThrows(ServiceException.class, () -> service.importUser(Collections.emptyList(), false, "qa"));
        verifyNoInteractions(mapper);
    }
}
