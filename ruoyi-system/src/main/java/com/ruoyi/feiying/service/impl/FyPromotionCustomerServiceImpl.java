package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyPromotionCustomer;
import com.ruoyi.feiying.mapper.FyPromotionCustomerMapper;
import com.ruoyi.feiying.service.IFyPromotionCustomerService;

/**
 * 推广客户佣金Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyPromotionCustomerServiceImpl implements IFyPromotionCustomerService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyPromotionCustomerMapper fyPromotionCustomerMapper;

    @Override
    public List<FyPromotionCustomer> selectFyPromotionCustomerList(FyPromotionCustomer fyPromotionCustomer)
    {
        return fyPromotionCustomerMapper.selectFyPromotionCustomerList(fyPromotionCustomer);
    }

    @Override
    public FyPromotionCustomer selectFyPromotionCustomerByCustomerId(Long customerId)
    {
        return fyPromotionCustomerMapper.selectFyPromotionCustomerByCustomerId(customerId);
    }

    @Override
    public int insertFyPromotionCustomer(FyPromotionCustomer fyPromotionCustomer)
    {
        businessValidator.validate(fyPromotionCustomer, true);
        fyPromotionCustomer.setCreateBy(OperatorUtils.current());
        fyPromotionCustomer.setCreateTime(DateUtils.getNowDate());
        return fyPromotionCustomerMapper.insertFyPromotionCustomer(fyPromotionCustomer);
    }

    @Override
    public int updateFyPromotionCustomer(FyPromotionCustomer fyPromotionCustomer)
    {
        businessValidator.validate(fyPromotionCustomer, false);
        fyPromotionCustomer.setUpdateBy(OperatorUtils.current());
        fyPromotionCustomer.setUpdateTime(DateUtils.getNowDate());
        return fyPromotionCustomerMapper.updateFyPromotionCustomer(fyPromotionCustomer);
    }

    @Override
    public int deleteFyPromotionCustomerByCustomerId(Long customerId)
    {
        return fyPromotionCustomerMapper.deleteFyPromotionCustomerByCustomerId(customerId);
    }

    @Override
    public int deleteFyPromotionCustomerByCustomerIds(Long[] customerIds)
    {
        return fyPromotionCustomerMapper.deleteFyPromotionCustomerByCustomerIds(customerIds);
    }
}
