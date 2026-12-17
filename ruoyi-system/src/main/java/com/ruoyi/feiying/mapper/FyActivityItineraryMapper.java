package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FyActivityItinerary;

/**
 * 活动行程Mapper接口
 *
 * @author feiying
 */
public interface FyActivityItineraryMapper
{
    /**
     * 查询活动行程列表
     */
    public List<FyActivityItinerary> selectFyActivityItineraryList(FyActivityItinerary fyActivityItinerary);

    /**
     * 查询活动行程
     */
    public FyActivityItinerary selectFyActivityItineraryByItineraryId(Long itineraryId);

    /**
     * 新增活动行程
     */
    public int insertFyActivityItinerary(FyActivityItinerary fyActivityItinerary);

    /**
     * 修改活动行程
     */
    public int updateFyActivityItinerary(FyActivityItinerary fyActivityItinerary);

    /**
     * 删除活动行程
     */
    public int deleteFyActivityItineraryByItineraryId(Long itineraryId);

    /**
     * 批量删除活动行程
     */
    public int deleteFyActivityItineraryByItineraryIds(Long[] itineraryIds);
}
