package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.service.IFyMemberService;

/**
 * 飞鹰会员Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyMemberServiceImpl implements IFyMemberService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private com.ruoyi.feiying.service.MemberIdentityService identity;
    @Autowired
    private FyMemberMapper fyMemberMapper;
    @Autowired
    private com.ruoyi.feiying.mapper.BusinessIntegrityMapper integrity;
    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Override
    public List<FyMember> selectFyMemberList(FyMember fyMember)
    {
        if (fyMember.getRealName() != null) fyMember.setRealName(fyMember.getRealName().trim());
        com.ruoyi.feiying.service.MemberIdentityService.prepareBirthdayFilter(fyMember);
        return fyMemberMapper.selectFyMemberList(fyMember);
    }

    @Override
    public FyMember selectFyMemberByMemberId(Long memberId)
    {
        return fyMemberMapper.selectFyMemberByMemberId(memberId);
    }

    @Override
    public int insertFyMember(FyMember fyMember)
    {
        businessValidator.validate(fyMember, true);
        identity.prepareNew(fyMember);
        String password = fyMember.getPassword();
        if (password == null || password.length() < 8 || password.length() > 64)
            throw new com.ruoyi.common.exception.ServiceException("初始密码须为8至64位");
        fyMember.setMemberId(null);
        fyMember.setPasswordHash(passwordEncoder.encode(password));
        fyMember.setPassword(null);
        fyMember.setEarnings(java.math.BigDecimal.ZERO);
        fyMember.setWithdrawable(java.math.BigDecimal.ZERO);
        fyMember.setCreateBy(OperatorUtils.current());
        fyMember.setCreateTime(DateUtils.getNowDate());
        return fyMemberMapper.insertFyMember(fyMember);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int updateFyMember(FyMember fyMember)
    {
        // 微信一键登录建的号没有手机号，后台表单提交回来是空串。
        // 编辑场景下空串按"本次不修改手机号"处理，否则运营改个昵称都保存不了；
        // 新增场景仍由 BusinessValidator 强制要求手机号。
        if (fyMember.getPhone() != null && fyMember.getPhone().trim().isEmpty())
        {
            fyMember.setPhone(null);
        }
        businessValidator.validate(fyMember, false);
        if (fyMember.getPassword() != null)
            throw new com.ruoyi.common.exception.ServiceException("资料编辑不支持修改登录密码");
        fyMember.setPasswordHash(null);
        fyMemberMapper.lockMember(fyMember.getMemberId());
        FyMember current = fyMemberMapper.selectFyMemberByMemberId(fyMember.getMemberId());
        if (current == null) throw new com.ruoyi.common.exception.ServiceException("会员不存在");
        if ((fyMember.getWithdrawable() != null && current.getWithdrawable().compareTo(fyMember.getWithdrawable()) != 0)
                || (fyMember.getEarnings() != null && current.getEarnings().compareTo(fyMember.getEarnings()) != 0))
            throw new com.ruoyi.common.exception.ServiceException("余额与收益不可通过资料编辑修改，请刷新数据");
        identity.prepare(fyMember, current);
        fyMember.setWithdrawable(null);
        fyMember.setEarnings(null);
        fyMember.setUpdateBy(OperatorUtils.current());
        fyMember.setUpdateTime(DateUtils.getNowDate());
        return fyMemberMapper.updateFyMember(fyMember);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyMemberByMemberId(Long memberId)
    {
        fyMemberMapper.lockMember(memberId);
        FyMember member = fyMemberMapper.selectFyMemberByMemberId(memberId);
        if (member == null) throw new com.ruoyi.common.exception.ServiceException("会员不存在");
        if (integrity.memberReferences(memberId) > 0 || member.getWithdrawable().signum() > 0 || member.getEarnings().signum() > 0)
            throw new com.ruoyi.common.exception.ServiceException("会员有业务记录或余额，请停用账号而非删除");
        return fyMemberMapper.deleteFyMemberByMemberId(memberId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyMemberByMemberIds(Long[] memberIds)
    {
        java.util.Arrays.sort(memberIds);
        int rows = 0;
        for (Long id : memberIds) rows += deleteFyMemberByMemberId(id);
        return rows;
    }
}
