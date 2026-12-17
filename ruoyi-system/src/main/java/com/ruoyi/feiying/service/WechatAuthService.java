package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.config.WechatAuthProperties;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.WechatIdentity;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.WechatBindingMapper;

@Service
public class WechatAuthService
{
    /** 未设置头像时的随包默认头像 */
    private static final String DEFAULT_AVATAR = "/static/images/member-avatar.jpg";

    private final WechatAuthProperties config;
    private final WechatCodeClient wechat;
    private final WechatBindingMapper bindings;
    private final FyMemberMapper members;
    private final AppTokenService tokens;
    private final MemberIdentityService identity;

    public WechatAuthService(WechatAuthProperties config, WechatCodeClient wechat, WechatBindingMapper bindings,
            FyMemberMapper members, AppTokenService tokens, MemberIdentityService identity)
    {
        this.config = config;
        this.wechat = wechat;
        this.bindings = bindings;
        this.members = members;
        this.tokens = tokens;
        this.identity = identity;
    }

    public boolean isEnabled() { return config.isEnabled(); }

    public Map<String, Boolean> bindingStatus(Long memberId)
    {
        activeMember(memberId);
        Map<String, Boolean> result = new LinkedHashMap<>();
        result.put("enabled", isEnabled());
        // Disabled deployments need not have the optional migration applied yet.
        result.put("bound", isEnabled() && bindings.wechatForMember(config.getAppId(), memberId) != null);
        return result;
    }

    /**
     * 微信一键登录：已绑定的直接换令牌，未绑定的当场建号并绑定。
     *
     * 自动建号的会员没有手机号和密码，登录身份只有这个微信绑定；
     * 昵称头像先给默认值，由会员自己在资料页补充。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> login(String code)
    {
        return login(code, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> login(String code, com.ruoyi.feiying.domain.dto.MemberIdentityRequest registration)
    {
        assertEnabled();
        WechatIdentity identity = wechat.exchange(code);
        Long memberId = bindings.memberForWechat(config.getAppId(), identity.getOpenId());
        if (memberId == null)
        {
            memberId = createMember(identity, registration);
        }
        members.lockMember(memberId);
        FyMember member = activeMember(memberId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", tokens.createToken(memberId));
        result.put("member", member);
        return result;
    }

    /** 首次微信登录时建号并写入绑定。 */
    private Long createMember(WechatIdentity identity, com.ruoyi.feiying.domain.dto.MemberIdentityRequest registration)
    {
        FyMember member = registration == null ? new FyMember() : registration.toMember();
        // Published older mini-programs have no registration identity form. Allow
        // them to join first; supplied identity still needs validation and consent.
        // Admin and phone/password registration keep their required identity rules.
        this.identity.prepare(member, null);
        // 手机号留空：唯一键要求这里必须是 NULL 而不是空串
        member.setPhone(null);
        member.setNickName(FyMember.DEFAULT_NICK_NAME);
        member.setAvatar(DEFAULT_AVATAR);
        member.setLevelName("探路者 Lv.1");
        member.setEarnings(BigDecimal.ZERO);
        member.setWithdrawable(BigDecimal.ZERO);
        member.setShareCount(0);
        member.setVisitCount(0);
        member.setConvertCount(0);
        member.setStatus("0");
        member.setCreateBy("wechat");
        member.setCreateTime(DateUtils.getNowDate());
        try
        {
            members.insertFyMember(member);
        }
        catch (DuplicateKeyException error)
        {
            // 只可能是 uk_member_phone：库里 phone 仍带默认值，迁移脚本没执行。
            // 启动自检已经会拦住这种部署，这里兜住万一，不要返回 500。
            throw new ServiceException("服务端账号配置异常，请联系管理员处理后重试", 503);
        }
        try
        {
            bindings.insert(member.getMemberId(), config.getAppId(), identity.getOpenId(), identity.getUnionId());
        }
        catch (DuplicateKeyException error)
        {
            // 同一个微信并发首次登录：抛出让整个事务回滚，不留下没有绑定的空会员，
            // 客户端重试时会走到上面已绑定的分支。
            throw new ServiceException("登录处理中，请重新点击登录", 409);
        }
        return member.getMemberId();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Boolean> bind(Long memberId, String code)
    {
        assertEnabled();
        activeMember(memberId);
        WechatIdentity identity = wechat.exchange(code);
        // READ_COMMITTED re-reads status/bindings after a wait on the same row lock
        // used by administrative disable/delete and concurrent binding operations.
        members.lockMember(memberId);
        activeMember(memberId);
        String existing = bindings.wechatForMember(config.getAppId(), memberId);
        if (existing != null)
        {
            if (!existing.equals(identity.getOpenId())) throw conflict();
            return Collections.singletonMap("bound", true);
        }
        Long owner = bindings.memberForWechat(config.getAppId(), identity.getOpenId());
        if (owner != null) throw conflict();
        try
        {
            bindings.insert(memberId, config.getAppId(), identity.getOpenId(), identity.getUnionId());
        }
        catch (DuplicateKeyException error)
        {
            // Handles two different members concurrently claiming one WeChat identity.
            throw conflict();
        }
        return Collections.singletonMap("bound", true);
    }

    private void assertEnabled()
    {
        if (!isEnabled()) throw new ServiceException("微信登录暂未开通，请稍后再试", 503);
    }

    private FyMember activeMember(Long memberId)
    {
        FyMember member = memberId == null ? null : members.selectFyMemberByMemberId(memberId);
        if (member == null) throw new ServiceException("会员不存在，请重新登录", 401);
        if (!"0".equals(member.getStatus())) throw new ServiceException("账号已停用，请联系客服", 403);
        return member;
    }

    private ServiceException conflict()
    {
        return new ServiceException("当前微信或会员已绑定其他账号，请使用原有账号登录", 409);
    }
}
