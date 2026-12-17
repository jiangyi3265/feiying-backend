package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyPromotionStat;

/**
 * 推广日统计Service接口
 *
 * @author feiying
 */
public interface IFyPromotionStatService
{
    /**
     * 查询推广日统计列表
     */
    public List<FyPromotionStat> selectFyPromotionStatList(FyPromotionStat fyPromotionStat);

    /**
     * 查询推广日统计
     */
    public FyPromotionStat selectFyPromotionStatByStatId(Long statId);

    /**
     * 新增推广日统计
     */
    public int insertFyPromotionStat(FyPromotionStat fyPromotionStat);

    /**
     * 修改推广日统计
     */
    public int updateFyPromotionStat(FyPromotionStat fyPromotionStat);

    /**
     * 删除推广日统计
     */
    public int deleteFyPromotionStatByStatId(Long statId);

    /**
     * 批量删除推广日统计
     */
    public int deleteFyPromotionStatByStatIds(Long[] statIds);
}
