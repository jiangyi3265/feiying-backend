package com.ruoyi.feiying.config;

import javax.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.ruoyi.feiying.mapper.SchemaCheckMapper;

/**
 * 微信一键登录的库结构自检。
 *
 * 一键登录会创建没有手机号的会员。fy_member.phone 带唯一键 uk_member_phone，
 * 如果它仍是 `default ''`，第一个会员能建成功，第二个就会撞唯一键——故障出现在
 * 上线之后、而且看起来像偶发的注册失败。所以在启动时就把这个前置条件查清楚。
 *
 * 只在微信登录启用时检查；检查语句本身失败（例如数据库账号读不到
 * information_schema）不阻断启动，只告警，避免自检反而把服务拖垮。
 *
 * @author feiying
 */
@Component
public class WechatSchemaCheck
{
    private static final Logger log = LoggerFactory.getLogger(WechatSchemaCheck.class);

    private static final String MIGRATION = "sql/feiying_migration_20260914_wechat_signup.sql";

    private final WechatAuthProperties config;

    private final SchemaCheckMapper schema;

    public WechatSchemaCheck(WechatAuthProperties config, SchemaCheckMapper schema)
    {
        this.config = config;
        this.schema = schema;
    }

    /**
     * 用 @PostConstruct 而不是 ApplicationReadyEvent：前者在 finishRefresh 之前执行，
     * 端口还没开始接受连接就失败，发布脚本的健康检查不会先看到一个短暂可用的实例。
     */
    @PostConstruct
    public void verify()
    {
        if (!config.isEnabled())
        {
            return;
        }
        String nullable;
        String columnDefault;
        try
        {
            nullable = schema.columnNullable("fy_member", "phone");
            columnDefault = schema.columnDefault("fy_member", "phone");
        }
        catch (Exception error)
        {
            log.warn("无法自检 fy_member.phone 的定义，请人工确认已执行 {}；微信一键登录建号依赖该列可为空", MIGRATION);
            return;
        }
        if (nullable == null)
        {
            throw new IllegalStateException("fy_member.phone 不存在，数据库结构与当前版本不匹配");
        }
        // 任何真实默认值都会让"不带手机号"的插入落到该值上；空串正是迁移前的破损状态，
        // 所以这里判断的是"有没有默认值"，不能把空串当成没有默认值。
        boolean hasDefault = columnDefault != null && !"NULL".equalsIgnoreCase(columnDefault.trim());
        if (!"YES".equalsIgnoreCase(nullable) || hasDefault)
        {
            throw new IllegalStateException("微信一键登录已启用，但 fy_member.phone 仍为非空或带默认值（is_nullable="
                    + nullable + ", column_default=" + columnDefault + "）。"
                    + "第二个没有手机号的会员会撞 uk_member_phone 唯一键。请先执行 " + MIGRATION + " 再启动后端。");
        }
        log.info("微信一键登录前置检查通过：fy_member.phone 允许为空");
    }
}
