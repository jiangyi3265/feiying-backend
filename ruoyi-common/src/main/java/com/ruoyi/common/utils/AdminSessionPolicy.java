package com.ruoyi.common.utils;

import java.util.Objects;
import com.ruoyi.common.core.domain.entity.SysUser;

/** Compare the authenticated snapshot before replacing it with fresh database data. */
public final class AdminSessionPolicy
{
    private AdminSessionPolicy() { }

    public static String version(SysUser user)
    {
        if (user == null || user.getPassword() == null) return null;
        return org.apache.commons.codec.digest.DigestUtils.sha256Hex(user.getUserId() + "|"
            + user.getUserName() + "|" + user.getAuthVersion() + "|" + user.getPassword());
    }

    public static boolean acceptsVersion(String version, SysUser current)
    {
        return version != null && current != null && "0".equals(current.getStatus())
            && "0".equals(current.getDelFlag()) && Objects.equals(version, version(current));
    }

    public static boolean accepts(SysUser snapshot, SysUser current)
    {
        return snapshot != null && current != null
            && "0".equals(current.getStatus()) && "0".equals(current.getDelFlag())
            && current.getPassword() != null
            && Objects.equals(snapshot.getUserId(), current.getUserId())
            && Objects.equals(snapshot.getUserName(), current.getUserName())
            && Objects.equals(snapshot.getPassword(), current.getPassword())
            && Objects.equals(snapshot.getAuthVersion(), current.getAuthVersion());
    }
}
