package com.ruoyi.feiying.domain;

/** Internal identity only. session_key is deliberately neither retained nor returned. */
public final class WechatIdentity
{
    private final String openId;
    private final String unionId;

    public WechatIdentity(String openId, String unionId)
    {
        this.openId = openId;
        this.unionId = unionId;
    }

    public String getOpenId() { return openId; }
    public String getUnionId() { return unionId; }
}
