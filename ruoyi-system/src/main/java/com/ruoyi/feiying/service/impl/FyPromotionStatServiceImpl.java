package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyPromotionStat;
import com.ruoyi.feiying.mapper.FyPromotionStatMapper;
import com.ruoyi.feiying.service.IFyPromotionStatService;

/**
 * 推广日统计Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyPromotionStatServiceImpl implements IFyPromotionStatService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyPromotionStatMapper fyPromotionStatMapper;

    @Override
    public List<FyPromotionStat> selectFyPromotionStatList(FyPromotionStat fyPromotionStat)
    {
        return fyPromotionStatMapper.selectFyPromotionStatList(fyPromotionStat);
    }

    @Override
    public FyPromotionStat selectFyPromotionStatByStatId(Long statId)
    {
        return fyPromotionStatMapper.selectFyPromotionStatByStatId(statId);
    }

    @Override
    public int insertFyPromotionStat(FyPromotionStat fyPromotionStat)
    {
        businessValidator.validate(fyPromotionStat, true);
        fyPromotionStat.setCreateBy(OperatorUtils.current());
        fyPromotionStat.setCreateTime(DateUtils.getNowDate());
        return fyPromotionStatMapper.insertFyPromotionStat(fyPromotionStat);
    }

    @Override
    public int updateFyPromotionStat(FyPromotionStat fyPromotionStat)
    {
        businessValidator.validate(fyPromotionStat, false);
        fyPromotionStat.setUpdateBy(OperatorUtils.current());
        fyPromotionStat.setUpdateTime(DateUtils.getNowDate());
        return fyPromotionStatMapper.updateFyPromotionStat(fyPromotionStat);
    }

    @Override
    public int deleteFyPromotionStatByStatId(Long statId)
    {
        return fyPromotionStatMapper.deleteFyPromotionStatByStatId(statId);
    }

    @Override
    public int deleteFyPromotionStatByStatIds(Long[] statIds)
    {
        return fyPromotionStatMapper.deleteFyPromotionStatByStatIds(statIds);
    }
}
