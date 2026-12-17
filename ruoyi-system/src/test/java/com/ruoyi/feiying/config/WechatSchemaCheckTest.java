package com.ruoyi.feiying.config;

import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.mapper.SchemaCheckMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WechatSchemaCheckTest
{
    private static final String APP_ID = "wx0123456789abcdef";

    private WechatSchemaCheck check(boolean enabled, String nullable, String columnDefault)
    {
        SchemaCheckMapper schema = mock(SchemaCheckMapper.class);
        when(schema.columnNullable("fy_member", "phone")).thenReturn(nullable);
        when(schema.columnDefault("fy_member", "phone")).thenReturn(columnDefault);
        WechatAuthProperties config = enabled
                ? new WechatAuthProperties(true, APP_ID, "test-only-secret")
                : new WechatAuthProperties(false, "", "");
        return new WechatSchemaCheck(config, schema);
    }

    @Test
    void migratedSchemaPasses()
    {
        assertDoesNotThrow(() -> check(true, "YES", null).verify());
    }

    @Test
    void emptyStringDefaultIsRejected()
    {
        // 迁移前的状态：phone 可空但 default ''，第二个无手机号会员会撞唯一键
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> check(true, "YES", "").verify());
        assertTrue(error.getMessage().contains("feiying_migration_20260914_wechat_signup.sql"), error.getMessage());
    }

    @Test
    void notNullColumnIsRejected()
    {
        assertThrows(IllegalStateException.class, () -> check(true, "NO", null).verify());
    }

    @Test
    void explicitNullDefaultIsAccepted()
    {
        // 个别驱动会把 DEFAULT NULL 读成字面量 "NULL"
        assertDoesNotThrow(() -> check(true, "YES", "NULL").verify());
    }

    @Test
    void missingColumnIsRejected()
    {
        assertThrows(IllegalStateException.class, () -> check(true, null, null).verify());
    }

    @Test
    void disabledIntegrationSkipsTheCheckEntirely()
    {
        SchemaCheckMapper schema = mock(SchemaCheckMapper.class);
        WechatSchemaCheck target = new WechatSchemaCheck(new WechatAuthProperties(false, "", ""), schema);
        assertDoesNotThrow(target::verify);
        verifyNoInteractions(schema);
    }

    @Test
    void unreadableSchemaWarnsInsteadOfBlockingStartup()
    {
        SchemaCheckMapper schema = mock(SchemaCheckMapper.class);
        when(schema.columnNullable(anyString(), anyString())).thenThrow(new RuntimeException("no access"));
        WechatSchemaCheck target = new WechatSchemaCheck(new WechatAuthProperties(true, APP_ID, "s"), schema);
        assertDoesNotThrow(target::verify);
    }
}
