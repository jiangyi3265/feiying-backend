package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyActivityItinerary;
import com.ruoyi.feiying.mapper.FyActivityItineraryMapper;
import com.ruoyi.feiying.service.IFyActivityItineraryService;

/**
 * 活动行程Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyActivityItineraryServiceImpl implements IFyActivityItineraryService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyActivityItineraryMapper fyActivityItineraryMapper;

    @Override
    public List<FyActivityItinerary> selectFyActivityItineraryList(FyActivityItinerary fyActivityItinerary)
    {
        return fyActivityItineraryMapper.selectFyActivityItineraryList(fyActivityItinerary);
    }

    @Override
    public FyActivityItinerary selectFyActivityItineraryByItineraryId(Long itineraryId)
    {
        return fyActivityItineraryMapper.selectFyActivityItineraryByItineraryId(itineraryId);
    }

    @Override
    public int insertFyActivityItinerary(FyActivityItinerary fyActivityItinerary)
    {
        businessValidator.validate(fyActivityItinerary, true);
        fyActivityItinerary.setCreateBy(OperatorUtils.current());
        fyActivityItinerary.setCreateTime(DateUtils.getNowDate());
        return fyActivityItineraryMapper.insertFyActivityItinerary(fyActivityItinerary);
    }

    @Override
    public int updateFyActivityItinerary(FyActivityItinerary fyActivityItinerary)
    {
        businessValidator.validate(fyActivityItinerary, false);
        fyActivityItinerary.setUpdateBy(OperatorUtils.current());
        fyActivityItinerary.setUpdateTime(DateUtils.getNowDate());
        return fyActivityItineraryMapper.updateFyActivityItinerary(fyActivityItinerary);
    }

    @Override
    public int deleteFyActivityItineraryByItineraryId(Long itineraryId)
    {
        return fyActivityItineraryMapper.deleteFyActivityItineraryByItineraryId(itineraryId);
    }

    @Override
    public int deleteFyActivityItineraryByItineraryIds(Long[] itineraryIds)
    {
        return fyActivityItineraryMapper.deleteFyActivityItineraryByItineraryIds(itineraryIds);
    }
}
