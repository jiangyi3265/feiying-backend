package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyPromotionCustomer;

/**
 * 推广客户佣金Service接口
 *
 * @author feiying
 */
public interface IFyPromotionCustomerService
{
    /**
     * 查询推广客户佣金列表
     */
    public List<FyPromotionCustomer> selectFyPromotionCustomerList(FyPromotionCustomer fyPromotionCustomer);

    /**
     * 查询推广客户佣金
     */
    public FyPromotionCustomer selectFyPromotionCustomerByCustomerId(Long customerId);

    /**
     * 新增推广客户佣金
     */
    public int insertFyPromotionCustomer(FyPromotionCustomer fyPromotionCustomer);

    /**
     * 修改推广客户佣金
     */
    public int updateFyPromotionCustomer(FyPromotionCustomer fyPromotionCustomer);

    /**
     * 删除推广客户佣金
     */
    public int deleteFyPromotionCustomerByCustomerId(Long customerId);

    /**
     * 批量删除推广客户佣金
     */
    public int deleteFyPromotionCustomerByCustomerIds(Long[] customerIds);
}
