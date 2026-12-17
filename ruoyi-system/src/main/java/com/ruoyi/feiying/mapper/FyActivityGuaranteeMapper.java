package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FyActivityGuarantee;

/**
 * 活动保障Mapper接口
 *
 * @author feiying
 */
public interface FyActivityGuaranteeMapper
{
    /**
     * 查询活动保障列表
     */
    public List<FyActivityGuarantee> selectFyActivityGuaranteeList(FyActivityGuarantee fyActivityGuarantee);

    /**
     * 查询活动保障
     */
    public FyActivityGuarantee selectFyActivityGuaranteeByGuaranteeId(Long guaranteeId);

    /**
     * 新增活动保障
     */
    public int insertFyActivityGuarantee(FyActivityGuarantee fyActivityGuarantee);

    /**
     * 修改活动保障
     */
    public int updateFyActivityGuarantee(FyActivityGuarantee fyActivityGuarantee);

    /**
     * 删除活动保障
     */
    public int deleteFyActivityGuaranteeByGuaranteeId(Long guaranteeId);

    /**
     * 批量删除活动保障
     */
    public int deleteFyActivityGuaranteeByGuaranteeIds(Long[] guaranteeIds);
}
