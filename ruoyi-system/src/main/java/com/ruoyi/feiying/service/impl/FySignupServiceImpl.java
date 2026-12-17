package com.ruoyi.feiying.service.impl;

import java.util.List;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.domain.FySignup;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.mapper.FySignupMapper;
import com.ruoyi.feiying.service.IFySignupService;

/**
 * 活动报名Service业务层处理
 *
 * @author feiying
 */
@Service
public class FySignupServiceImpl implements IFySignupService
{
    private static final String STATUS_CANCELLED = "已取消";
    private static final Set<String> ALLOWED_STATUSES = new HashSet<>(Arrays.asList(
            "待付款", "进行中", "已完成", "退款中", "已退款", STATUS_CANCELLED));

    @Autowired
    private FySignupMapper fySignupMapper;

    @Autowired
    private FyActivityMapper fyActivityMapper;

    @Override
    public List<FySignup> selectFySignupList(FySignup fySignup)
    {
        return fySignupMapper.selectFySignupList(fySignup);
    }

    @Override
    public FySignup selectFySignupBySignupId(Long signupId)
    {
        return fySignupMapper.selectFySignupBySignupId(signupId);
    }

    @Override
    public int insertFySignup(FySignup fySignup)
    {
        throw new ServiceException("报名只允许由用户端发起，后台不可绕过名额校验新增");
    }

    @Override
    @Transactional
    public int updateFySignup(FySignup fySignup)
    {
        FySignup existing = requireSignup(fySignup == null ? null : fySignup.getSignupId());
        rejectImmutableChanges(existing, fySignup);
        if (fySignup.getCompanions() != null && !Objects.equals(existing.getCompanions(), fySignup.getCompanions()))
            throw new ServiceException("同行人名单由用户端维护，请刷新查看最新报名");
        // 后台仅查看名单，避免较早打开的管理表单覆盖用户刚补充的家人。
        fySignup.setCompanions(null);
        fySignup.setCompanionsVersion(null);
        String targetStatus = fySignup.getSignupStatus() == null
                ? existing.getSignupStatus() : fySignup.getSignupStatus();
        if ("已完成".equals(targetStatus) && fySignupMapper.countPendingRefund(existing.getSignupId()) > 0)
            throw new ServiceException("该报名有待审核的退款申请，请先在活动报名退款中处理");
        if (Arrays.asList("退款中", "已退款").contains(targetStatus) && !Objects.equals(targetStatus, existing.getSignupStatus()))
            throw new ServiceException("退款状态由审核和支付渠道维护，不能手工修改");
        if (fySignupMapper.selectSignupPaymentIdForUpdate(existing.getSignupId()) != null
                && !Objects.equals(targetStatus, existing.getSignupStatus())
                && !("进行中".equals(existing.getSignupStatus()) && "已完成".equals(targetStatus)))
            throw new ServiceException("该报名已接入在线支付，付款和取消须通过支付核验流程处理，后台不能直接改状态");
        if (!ALLOWED_STATUSES.contains(targetStatus))
        {
            throw new ServiceException("报名状态不合法");
        }
        if ("已完成".equals(existing.getSignupStatus()) && !"已完成".equals(targetStatus))
        {
            throw new ServiceException("已完成报名不可回退状态");
        }
        boolean cancelling = !STATUS_CANCELLED.equals(existing.getSignupStatus())
                && STATUS_CANCELLED.equals(targetStatus);
        boolean reopening = STATUS_CANCELLED.equals(existing.getSignupStatus())
                && !STATUS_CANCELLED.equals(targetStatus);
        if (cancelling)
        {
            fyActivityMapper.decreaseJoined(existing.getActivityId(), safePeople(existing));
        }
        else if (reopening && fyActivityMapper.increaseJoined(existing.getActivityId(), safePeople(existing)) == 0)
        {
            throw new ServiceException("活动名额不足，无法恢复该报名");
        }
        fySignup.setSignupStatus(targetStatus);
        fySignup.setUpdateBy(OperatorUtils.current());
        fySignup.setUpdateTime(DateUtils.getNowDate());
        int rows = fySignupMapper.updateFySignup(fySignup);
        if (cancelling || reopening) refreshRecruitStatus(existing.getActivityId());
        return rows;
    }

    @Override
    @Transactional
    public int deleteFySignupBySignupId(Long signupId)
    {
        FySignup existing = requireSignup(signupId);
        if (fySignupMapper.selectSignupPaymentIdForUpdate(signupId) != null)
            throw new ServiceException("该报名已有在线支付记录，不能删除；请保留记录供支付和退款核对");
        boolean releasingSeats = !STATUS_CANCELLED.equals(existing.getSignupStatus());
        if (releasingSeats)
        {
            fyActivityMapper.decreaseJoined(existing.getActivityId(), safePeople(existing));
        }
        int rows = fySignupMapper.deleteFySignupBySignupId(signupId);
        if (releasingSeats) refreshRecruitStatus(existing.getActivityId());
        return rows;
    }

    @Override
    @Transactional
    public int deleteFySignupBySignupIds(Long[] signupIds)
    {
        int rows = 0;
        if (signupIds != null)
        {
            for (Long signupId : signupIds)
            {
                rows += deleteFySignupBySignupId(signupId);
            }
        }
        return rows;
    }

    private FySignup requireSignup(Long signupId)
    {
        if (signupId == null)
        {
            throw new ServiceException("报名ID不能为空");
        }
        FySignup existing = fySignupMapper.selectFySignupForUpdate(signupId);
        if (existing == null)
        {
            throw new ServiceException("报名记录不存在");
        }
        return existing;
    }

    private void rejectImmutableChanges(FySignup oldValue, FySignup newValue)
    {
        if ((newValue.getSignupNo() != null && !Objects.equals(oldValue.getSignupNo(), newValue.getSignupNo()))
                || (newValue.getRequestId() != null && !Objects.equals(oldValue.getRequestId(), newValue.getRequestId()))
                || (newValue.getActivityId() != null && !Objects.equals(oldValue.getActivityId(), newValue.getActivityId()))
                || (newValue.getMemberId() != null && !Objects.equals(oldValue.getMemberId(), newValue.getMemberId()))
                || (newValue.getVehicleId() != null && !Objects.equals(oldValue.getVehicleId(), newValue.getVehicleId()))
                || (newValue.getPeopleNum() != null && !Objects.equals(oldValue.getPeopleNum(), newValue.getPeopleNum()))
                || (newValue.getAmount() != null && oldValue.getAmount() != null
                    && oldValue.getAmount().compareTo(newValue.getAmount()) != 0))
        {
            throw new ServiceException("活动、会员、车辆、人数、金额和单号不可在后台修改");
        }
    }

    private int safePeople(FySignup signup)
    {
        return signup.getPeopleNum() == null || signup.getPeopleNum() < 1 ? 1 : signup.getPeopleNum();
    }

    private void refreshRecruitStatus(Long activityId)
    {
        FyActivity activity = fyActivityMapper.selectFyActivityByActivityId(activityId);
        if (activity == null || !"0".equals(activity.getStatus()))
        {
            return;
        }
        int joined = activity.getJoined() == null ? 0 : activity.getJoined();
        int capacity = activity.getCapacity() == null ? 0 : activity.getCapacity();
        if (fyActivityMapper.countManualRecruitClosure(activityId) > 0)
        {
            return;
        }
        String status = capacity > 0 && joined >= capacity ? "已结束"
                : capacity > 0 && capacity - joined <= 6 ? "即将满员" : "招募中";
        if (!status.equals(activity.getRecruitStatus()))
        {
            FyActivity update = new FyActivity();
            update.setActivityId(activityId);
            update.setRecruitStatus(status);
            update.setUpdateBy(OperatorUtils.current());
            update.setUpdateTime(DateUtils.getNowDate());
            fyActivityMapper.updateRecruitStatusAutomatically(update);
        }
    }
}
