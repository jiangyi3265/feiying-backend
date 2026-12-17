package com.ruoyi.feiying.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.AdminSessionPolicy;

class AdminSessionPolicyTest
{
    private SysUser user() {
        SysUser user = new SysUser(100L);
        user.setUserName("test-admin"); user.setPassword("stored-password-hash");
        user.setStatus("0"); user.setDelFlag("0"); user.setAuthVersion(0L);
        return user;
    }
    @Test void unchangedSessionAccepted() { assertTrue(AdminSessionPolicy.accepts(user(), user())); }
    @Test void redisVersionDoesNotDependOnPasswordSerialization() {
        String version = AdminSessionPolicy.version(user());
        assertTrue(AdminSessionPolicy.acceptsVersion(version, user()));
        assertFalse(AdminSessionPolicy.acceptsVersion(null, user()));
        SysUser current = user(); current.setAuthVersion(1L);
        assertFalse(AdminSessionPolicy.acceptsVersion(version, current));
        current = user(); current.setPassword("changed");
        assertFalse(AdminSessionPolicy.acceptsVersion(version, current));
    }
    @Test void missingUserRejected() {
        assertFalse(AdminSessionPolicy.accepts(null, user()));
        assertFalse(AdminSessionPolicy.accepts(user(), null));
    }
    @Test void disabledOrDeletedRejected() {
        SysUser current = user(); current.setStatus("1"); assertFalse(AdminSessionPolicy.accepts(user(), current));
        current.setStatus("0"); current.setDelFlag("2"); assertFalse(AdminSessionPolicy.accepts(user(), current));
    }
    @Test void reenabledSessionDoesNotRevive() {
        SysUser current = user(); current.setAuthVersion(2L); assertFalse(AdminSessionPolicy.accepts(user(), current));
    }
    @Test void passwordResetRevokesOtherSessions() {
        SysUser current = user(); current.setPassword("new-password-hash"); assertFalse(AdminSessionPolicy.accepts(user(), current));
    }
    @Test void identityOrMissingCredentialRejected() {
        SysUser current = user(); current.setUserId(101L); assertFalse(AdminSessionPolicy.accepts(user(), current));
        current = user(); current.setUserName("different"); assertFalse(AdminSessionPolicy.accepts(user(), current));
        current = user(); current.setPassword(null); assertFalse(AdminSessionPolicy.accepts(user(), current));
    }
}
