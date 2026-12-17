package com.ruoyi.feiying.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyWithdraw;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.FyWithdrawMapper;
import com.ruoyi.feiying.service.IFyWithdrawService;
import com.ruoyi.feiying.util.OperatorUtils;

/**
 * 提现申请Service业务层处理
 *
 * 提交提现时已经从会员可提现余额中扣减，所以这里负责审核后的账目闭环：
 * 驳回要把金额退回余额，通过或驳回都要记审核时间。
 *
 * @author feiying
 */
@Service
public class FyWithdrawServiceImpl implements IFyWithdrawService
{
    /** 待审核 */
    private static final String STATUS_PENDING = "待审核";

    /** 已驳回 */
    private static final String STATUS_REJECTED = "已驳回";

    /** 已打款 */
    private static final String STATUS_APPROVED = "已打款";

    private static final Set<String> ALLOWED_STATUSES = new HashSet<>(Arrays.asList(
            STATUS_PENDING, STATUS_APPROVED, STATUS_REJECTED));

    @Autowired
    private FyWithdrawMapper fyWithdrawMapper;

    @Autowired
    private FyMemberMapper fyMemberMapper;

    @Override
    public List<FyWithdraw> selectFyWithdrawList(FyWithdraw fyWithdraw)
    {
        return fyWithdrawMapper.selectFyWithdrawList(fyWithdraw);
    }

    @Override
    public FyWithdraw selectFyWithdrawByWithdrawId(Long withdrawId)
    {
        return fyWithdrawMapper.selectFyWithdrawByWithdrawId(withdrawId);
    }

    @Override
    public int insertFyWithdraw(FyWithdraw fyWithdraw)
    {
        throw new ServiceException("提现申请只允许由用户端发起，后台不可直接新增");
    }

    @Override
    @Transactional
    public int updateFyWithdraw(FyWithdraw fyWithdraw)
    {
        FyWithdraw exist = fyWithdrawMapper.selectFyWithdrawForUpdate(fyWithdraw.getWithdrawId());
        if (exist == null)
        {
            throw new ServiceException("提现申请不存在");
        }
        if (fyWithdraw.getRequestId() != null && !Objects.equals(exist.getRequestId(), fyWithdraw.getRequestId()))
        {
            throw new ServiceException("提现请求标识不可修改");
        }
        if (fyWithdraw.getAuditTime() != null && !Objects.equals(exist.getAuditTime(), fyWithdraw.getAuditTime()))
        {
            throw new ServiceException("审核时间由服务器生成，不可修改");
        }
        fyWithdraw.setAuditTime(exist.getAuditTime());
        if ((fyWithdraw.getMemberId() != null && !Objects.equals(exist.getMemberId(), fyWithdraw.getMemberId()))
                || (fyWithdraw.getAmount() != null && exist.getAmount() != null
                    && exist.getAmount().compareTo(fyWithdraw.getAmount()) != 0))
        {
            throw new ServiceException("提现会员和金额不可修改");
        }
        String targetStatus = fyWithdraw.getWithdrawStatus() == null
                ? exist.getWithdrawStatus() : fyWithdraw.getWithdrawStatus();
        if (!ALLOWED_STATUSES.contains(targetStatus))
        {
            throw new ServiceException("提现状态不合法");
        }
        // An audit form is not evidence of a bank/WeChat transfer. Only a future
        // verified provider callback/reconciliation service may settle a payout.
        if (STATUS_APPROVED.equals(targetStatus) && !STATUS_APPROVED.equals(exist.getWithdrawStatus()))
        {
            throw new ServiceException("真实打款渠道尚未开通，不能手工标记已打款；请等待渠道核验", 503);
        }
        if (!STATUS_PENDING.equals(exist.getWithdrawStatus())
                && !Objects.equals(exist.getWithdrawStatus(), targetStatus))
        {
            throw new ServiceException("已审核提现不可再次修改状态");
        }
        fyWithdraw.setWithdrawStatus(targetStatus);
        boolean leavingPending = exist != null && STATUS_PENDING.equals(exist.getWithdrawStatus())
                && fyWithdraw.getWithdrawStatus() != null
                && !STATUS_PENDING.equals(fyWithdraw.getWithdrawStatus());

        if (leavingPending)
        {
            fyWithdraw.setAuditTime(DateUtils.getNowDate());
            if (STATUS_REJECTED.equals(fyWithdraw.getWithdrawStatus()))
            {
                refund(exist);
            }
        }

        fyWithdraw.setUpdateBy(OperatorUtils.current());
        fyWithdraw.setUpdateTime(DateUtils.getNowDate());
        return fyWithdrawMapper.updateFyWithdraw(fyWithdraw);
    }

    @Override
    @Transactional
    public int deleteFyWithdrawByWithdrawId(Long withdrawId)
    {
        FyWithdraw exist = fyWithdrawMapper.selectFyWithdrawForUpdate(withdrawId);
        if (exist == null)
        {
            throw new ServiceException("提现申请不存在");
        }
        if (!STATUS_PENDING.equals(exist.getWithdrawStatus()))
        {
            throw new ServiceException("已审核提现记录必须保留，不允许删除");
        }
        refund(exist);
        return fyWithdrawMapper.deleteFyWithdrawByWithdrawId(withdrawId);
    }

    @Override
    @Transactional
    public int deleteFyWithdrawByWithdrawIds(Long[] withdrawIds)
    {
        int rows = 0;
        if (withdrawIds != null)
        {
            for (Long withdrawId : withdrawIds)
            {
                rows += deleteFyWithdrawByWithdrawId(withdrawId);
            }
        }
        return rows;
    }

    /** 驳回时把提现金额退回会员可提现余额 */
    private void refund(FyWithdraw withdraw)
    {
        if (withdraw.getMemberId() == null || withdraw.getAmount() == null
                || withdraw.getAmount().compareTo(BigDecimal.ZERO) <= 0)
        {
            return;
        }
        if (fyMemberMapper.refundWithdrawable(withdraw.getMemberId(), withdraw.getAmount()) == 0)
        {
            throw new ServiceException("会员不存在，提现金额无法退回");
        }
    }
}
