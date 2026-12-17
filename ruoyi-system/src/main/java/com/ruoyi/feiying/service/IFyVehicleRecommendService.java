package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyVehicleRecommend;

/**
 * 改装推荐Service接口
 *
 * @author feiying
 */
public interface IFyVehicleRecommendService
{
    /**
     * 查询改装推荐列表
     */
    public List<FyVehicleRecommend> selectFyVehicleRecommendList(FyVehicleRecommend fyVehicleRecommend);

    /**
     * 查询改装推荐
     */
    public FyVehicleRecommend selectFyVehicleRecommendByRecommendId(Long recommendId);

    /**
     * 新增改装推荐
     */
    public int insertFyVehicleRecommend(FyVehicleRecommend fyVehicleRecommend);

    /**
     * 修改改装推荐
     */
    public int updateFyVehicleRecommend(FyVehicleRecommend fyVehicleRecommend);

    /**
     * 删除改装推荐
     */
    public int deleteFyVehicleRecommendByRecommendId(Long recommendId);

    /**
     * 批量删除改装推荐
     */
    public int deleteFyVehicleRecommendByRecommendIds(Long[] recommendIds);
}
