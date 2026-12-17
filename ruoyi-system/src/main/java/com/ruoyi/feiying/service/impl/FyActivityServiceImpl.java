package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.service.IFyActivityService;

/**
 * 越野活动Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyActivityServiceImpl implements IFyActivityService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyActivityMapper fyActivityMapper;
    @Autowired
    private com.ruoyi.feiying.operations.OperationsService operationsService;
    @Autowired
    private com.ruoyi.feiying.operations.TripForecastService tripForecastService;

    @Override
    public List<FyActivity> selectFyActivityList(FyActivity fyActivity)
    {
        return fyActivityMapper.selectFyActivityList(fyActivity);
    }

    @Override
    public FyActivity selectFyActivityByActivityId(Long activityId)
    {
        return fyActivityMapper.selectFyActivityByActivityId(activityId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int insertFyActivity(FyActivity fyActivity)
    {
        businessValidator.validate(fyActivity, true);
        fyActivity.setJoined(0);
        fyActivity.setCreateBy(OperatorUtils.current());
        fyActivity.setCreateTime(DateUtils.getNowDate());
        int rows=fyActivityMapper.insertFyActivity(fyActivity);
        saveRecruitClosure(fyActivity);
        saveBookingTrip(fyActivity);
        return rows;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int updateFyActivity(FyActivity fyActivity)
    {
        businessValidator.validate(fyActivity, false);
        FyActivity current = fyActivityMapper.selectFyActivityForUpdate(fyActivity.getActivityId());
        if (current == null) throw new com.ruoyi.common.exception.ServiceException("活动不存在");
        if (fyActivity.getJoined() != null && !fyActivity.getJoined().equals(current.getJoined()))
            throw new com.ruoyi.common.exception.ServiceException("已报名人数由报名记录计算，请刷新活动后重试");
        if (fyActivity.getCapacity() != null && fyActivity.getCapacity() < current.getJoined())
            throw new com.ruoyi.common.exception.ServiceException("名额不能少于已报名人数");
        fyActivity.setJoined(null);
        int rows=updateFields(fyActivity);
        saveRecruitClosure(fyActivity);
        saveBookingTrip(fyActivity);
        return rows;
    }

    @Override
    public int updateActivityContent(FyActivity content)
    {
        businessValidator.validate(content, false);
        return updateFields(content);
    }

    private int updateFields(FyActivity activity)
    {
        activity.setUpdateBy(OperatorUtils.current());
        activity.setUpdateTime(DateUtils.getNowDate());
        return fyActivityMapper.updateFyActivity(activity);
    }

    private void saveRecruitClosure(FyActivity activity)
    {
        // Only an authorized admin save establishes intent; never bind this marker from a client.
        // Saving a full form that says "已结束" conservatively means keep it closed.
        if (activity.getRecruitStatus() != null)
        {
            if (!java.util.Arrays.asList("招募中", "即将满员", "已结束").contains(activity.getRecruitStatus()))
                throw new com.ruoyi.common.exception.ServiceException("招募状态不合法");
            fyActivityMapper.setManualRecruitClosure(activity.getActivityId(), "已结束".equals(activity.getRecruitStatus()));
        }
    }

    private void saveBookingTrip(FyActivity activity)
    {
        Long templateId = null;
        if(activity.getBookingTrip()!=null)
        {
            java.util.Map<String,Object> trip = operationsService.saveActivityTrip(activity.getActivityId(),activity.getBookingTrip(),OperatorUtils.current());
            if (trip != null) templateId = com.ruoyi.feiying.operations.OperationsValues.number(trip,"id");
        }
        tripForecastService.synchronize(activity.getActivityId(),templateId,OperatorUtils.current());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyActivityByActivityId(Long activityId)
    {
        if (fyActivityMapper.selectFyActivityForUpdate(activityId) == null)
            throw new com.ruoyi.common.exception.ServiceException("活动不存在");
        if (fyActivityMapper.countSignups(activityId) > 0)
            throw new com.ruoyi.common.exception.ServiceException("活动存在报名记录，请下架而非删除");
        if (fyActivityMapper.selectRelatedTripForUpdate(activityId) != null)
            throw new com.ruoyi.common.exception.ServiceException("活动已关联团期，请下架而非删除，以保留报名和领队记录");
        return fyActivityMapper.deleteFyActivityByActivityId(activityId);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public int deleteFyActivityByActivityIds(Long[] activityIds)
    {
        int rows = 0;
        java.util.Arrays.sort(activityIds);
        for (Long id : activityIds) rows += deleteFyActivityByActivityId(id);
        return rows;
    }
}
