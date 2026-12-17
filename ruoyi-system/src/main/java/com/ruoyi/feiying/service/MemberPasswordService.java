package com.ruoyi.feiying.service;

import java.security.SecureRandom;
import java.util.Collections;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.util.OperatorUtils;

/** Administrative recovery never reveals the previous password or modifies membership data. */
@Service
public class MemberPasswordService
{
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private final FyMemberMapper members;
    private final PasswordEncoder encoder;
    private final AppTokenService tokens;

    public MemberPasswordService(FyMemberMapper members, PasswordEncoder encoder, AppTokenService tokens)
    {
        this.members = members;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional
    public Map<String, String> reset(Long memberId)
    {
        if (memberId == null || memberId <= 0) throw new ServiceException("请选择需要重置密码的会员", 400);
        members.lockMember(memberId);
        FyMember member = members.selectFyMemberByMemberId(memberId);
        if (member == null) throw new ServiceException("会员不存在", 404);
        if (!"0".equals(member.getStatus())) throw new ServiceException("该会员已停用，不能重置密码", 409);
        if (member.getPhone() == null || !member.getPhone().matches("1[3-9][0-9]{9}"))
            throw new ServiceException("该会员没有手机号登录账号，请使用微信一键登录", 409);
        String password;
        do
        {
            StringBuilder value = new StringBuilder(16);
            for (int i = 0; i < 16; i++) value.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
            password = value.toString();
        } while (!password.matches(".*[A-Z].*") || !password.matches(".*[a-z].*") || !password.matches(".*[0-9].*"));
        if (members.resetPassword(memberId, encoder.encode(password), OperatorUtils.current()) != 1)
            throw new ServiceException("会员状态已变化，请刷新后重试", 409);
        tokens.clearLoginFailures(member.getPhone());
        return Collections.singletonMap("newPassword", password);
    }
}
