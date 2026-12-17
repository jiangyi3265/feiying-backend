package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyActivity;

/**
 * 越野活动Service接口
 *
 * @author feiying
 */
public interface IFyActivityService
{
    /**
     * 查询越野活动列表
     */
    public List<FyActivity> selectFyActivityList(FyActivity fyActivity);

    /**
     * 查询越野活动
     */
    public FyActivity selectFyActivityByActivityId(Long activityId);

    /**
     * 新增越野活动
     */
    public int insertFyActivity(FyActivity fyActivity);

    /**
     * 修改越野活动
     */
    public int updateFyActivity(FyActivity fyActivity);

    /** Validated editorial patch assembled by the activity draft service under its activity lock. */
    public int updateActivityContent(FyActivity content);

    /**
     * 删除越野活动
     */
    public int deleteFyActivityByActivityId(Long activityId);

    /**
     * 批量删除越野活动
     */
    public int deleteFyActivityByActivityIds(Long[] activityIds);
}
