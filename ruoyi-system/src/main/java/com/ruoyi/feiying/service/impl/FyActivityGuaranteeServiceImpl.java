package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyActivityGuarantee;
import com.ruoyi.feiying.mapper.FyActivityGuaranteeMapper;
import com.ruoyi.feiying.service.IFyActivityGuaranteeService;

/**
 * 活动保障Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyActivityGuaranteeServiceImpl implements IFyActivityGuaranteeService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyActivityGuaranteeMapper fyActivityGuaranteeMapper;

    @Override
    public List<FyActivityGuarantee> selectFyActivityGuaranteeList(FyActivityGuarantee fyActivityGuarantee)
    {
        return fyActivityGuaranteeMapper.selectFyActivityGuaranteeList(fyActivityGuarantee);
    }

    @Override
    public FyActivityGuarantee selectFyActivityGuaranteeByGuaranteeId(Long guaranteeId)
    {
        return fyActivityGuaranteeMapper.selectFyActivityGuaranteeByGuaranteeId(guaranteeId);
    }

    @Override
    public int insertFyActivityGuarantee(FyActivityGuarantee fyActivityGuarantee)
    {
        businessValidator.validate(fyActivityGuarantee, true);
        fyActivityGuarantee.setCreateBy(OperatorUtils.current());
        fyActivityGuarantee.setCreateTime(DateUtils.getNowDate());
        return fyActivityGuaranteeMapper.insertFyActivityGuarantee(fyActivityGuarantee);
    }

    @Override
    public int updateFyActivityGuarantee(FyActivityGuarantee fyActivityGuarantee)
    {
        businessValidator.validate(fyActivityGuarantee, false);
        fyActivityGuarantee.setUpdateBy(OperatorUtils.current());
        fyActivityGuarantee.setUpdateTime(DateUtils.getNowDate());
        return fyActivityGuaranteeMapper.updateFyActivityGuarantee(fyActivityGuarantee);
    }

    @Override
    public int deleteFyActivityGuaranteeByGuaranteeId(Long guaranteeId)
    {
        return fyActivityGuaranteeMapper.deleteFyActivityGuaranteeByGuaranteeId(guaranteeId);
    }

    @Override
    public int deleteFyActivityGuaranteeByGuaranteeIds(Long[] guaranteeIds)
    {
        return fyActivityGuaranteeMapper.deleteFyActivityGuaranteeByGuaranteeIds(guaranteeIds);
    }
}
