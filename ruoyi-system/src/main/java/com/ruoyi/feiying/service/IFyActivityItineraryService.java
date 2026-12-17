package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyActivityItinerary;

/**
 * 活动行程Service接口
 *
 * @author feiying
 */
public interface IFyActivityItineraryService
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
