package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyVehicleRecommend;
import com.ruoyi.feiying.mapper.FyVehicleRecommendMapper;
import com.ruoyi.feiying.service.IFyVehicleRecommendService;

/**
 * 改装推荐Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyVehicleRecommendServiceImpl implements IFyVehicleRecommendService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyVehicleRecommendMapper fyVehicleRecommendMapper;

    @Override
    public List<FyVehicleRecommend> selectFyVehicleRecommendList(FyVehicleRecommend fyVehicleRecommend)
    {
        return fyVehicleRecommendMapper.selectFyVehicleRecommendList(fyVehicleRecommend);
    }

    @Override
    public FyVehicleRecommend selectFyVehicleRecommendByRecommendId(Long recommendId)
    {
        return fyVehicleRecommendMapper.selectFyVehicleRecommendByRecommendId(recommendId);
    }

    @Override
    public int insertFyVehicleRecommend(FyVehicleRecommend fyVehicleRecommend)
    {
        com.ruoyi.feiying.util.VehicleRecommendationRules.validate(fyVehicleRecommend);
        businessValidator.validate(fyVehicleRecommend, true);
        fyVehicleRecommend.setCreateBy(OperatorUtils.current());
        fyVehicleRecommend.setCreateTime(DateUtils.getNowDate());
        return fyVehicleRecommendMapper.insertFyVehicleRecommend(fyVehicleRecommend);
    }

    @Override
    public int updateFyVehicleRecommend(FyVehicleRecommend fyVehicleRecommend)
    {
        com.ruoyi.feiying.util.VehicleRecommendationRules.validate(fyVehicleRecommend);
        businessValidator.validate(fyVehicleRecommend, false);
        fyVehicleRecommend.setUpdateBy(OperatorUtils.current());
        fyVehicleRecommend.setUpdateTime(DateUtils.getNowDate());
        return fyVehicleRecommendMapper.updateFyVehicleRecommend(fyVehicleRecommend);
    }

    @Override
    public int deleteFyVehicleRecommendByRecommendId(Long recommendId)
    {
        return fyVehicleRecommendMapper.deleteFyVehicleRecommendByRecommendId(recommendId);
    }

    @Override
    public int deleteFyVehicleRecommendByRecommendIds(Long[] recommendIds)
    {
        return fyVehicleRecommendMapper.deleteFyVehicleRecommendByRecommendIds(recommendIds);
    }
}
