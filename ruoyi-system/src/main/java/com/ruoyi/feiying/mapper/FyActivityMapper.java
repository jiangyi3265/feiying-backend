package com.ruoyi.feiying.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.feiying.domain.FyActivity;

/**
 * 越野活动Mapper接口
 *
 * @author feiying
 */
public interface FyActivityMapper
{
    FyActivity selectFyActivityForUpdate(Long activityId);

    @org.apache.ibatis.annotations.Delete("delete from fy_activity_itinerary where activity_id=#{activityId}")
    int deleteItinerariesForActivity(@Param("activityId") long activityId);

    @org.apache.ibatis.annotations.Delete("delete from fy_activity_guarantee where activity_id=#{activityId}")
    int deleteGuaranteesForActivity(@Param("activityId") long activityId);

    /** Closure origin is server-owned and deliberately absent from the public activity bean. */
    @org.apache.ibatis.annotations.Select("select count(*) from fy_activity where activity_id=#{activityId} and recruit_closed_manually=1")
    int countManualRecruitClosure(Long activityId);

    @org.apache.ibatis.annotations.Update("update fy_activity set recruit_closed_manually=#{closed} where activity_id=#{activityId}")
    int setManualRecruitClosure(@Param("activityId") Long activityId, @Param("closed") boolean closed);

    /** Guard the write itself: an earlier snapshot read cannot override a concurrent admin closure. */
    @org.apache.ibatis.annotations.Update("update fy_activity set recruit_status=#{recruitStatus},update_by=#{updateBy},update_time=#{updateTime} where activity_id=#{activityId} and recruit_closed_manually=0 and status='0' and del_flag='0'")
    int updateRecruitStatusAutomatically(FyActivity activity);

    @org.apache.ibatis.annotations.Select("select count(*) from fy_signup where activity_id = #{activityId} and del_flag = '0'")
    int countSignups(Long activityId);

    @org.apache.ibatis.annotations.Select("select id from fy_trip where activity_id = #{activityId} order by id limit 1 for update")
    Long selectRelatedTripForUpdate(Long activityId);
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

    /**
     * 删除越野活动
     */
    public int deleteFyActivityByActivityId(Long activityId);

    /**
     * 批量删除越野活动
     */
    public int deleteFyActivityByActivityIds(Long[] activityIds);

    /**
     * 占用名额：在一条语句里完成「校验剩余名额 + 累加已报名人数」，
     * 避免并发报名各自读到旧值造成超卖。返回 0 表示名额不足。
     */
    public int increaseJoined(@Param("activityId") Long activityId, @Param("people") int people);

    /** 取消报名或删除有效报名时归还名额，最低回退到0 */
    public int decreaseJoined(@Param("activityId") Long activityId, @Param("people") int people);
}
