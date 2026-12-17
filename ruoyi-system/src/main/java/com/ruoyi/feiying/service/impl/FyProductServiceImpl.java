package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyProduct;
import com.ruoyi.feiying.mapper.FyProductMapper;
import com.ruoyi.feiying.service.IFyProductService;

/**
 * 越野装备商品Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyProductServiceImpl implements IFyProductService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyProductMapper fyProductMapper;

    @Override
    public List<FyProduct> selectFyProductList(FyProduct fyProduct)
    {
        return fyProductMapper.selectFyProductList(fyProduct);
    }

    @Override
    public FyProduct selectFyProductByProductId(Long productId)
    {
        return fyProductMapper.selectFyProductByProductId(productId);
    }

    @Override
    public int insertFyProduct(FyProduct fyProduct)
    {
        businessValidator.validate(fyProduct, true);
        fyProduct.setCreateBy(OperatorUtils.current());
        fyProduct.setCreateTime(DateUtils.getNowDate());
        return fyProductMapper.insertFyProduct(fyProduct);
    }

    @Override
    public int updateFyProduct(FyProduct fyProduct)
    {
        businessValidator.validate(fyProduct, false);
        fyProduct.setUpdateBy(OperatorUtils.current());
        fyProduct.setUpdateTime(DateUtils.getNowDate());
        return fyProductMapper.updateFyProduct(fyProduct);
    }

    @Override
    public int deleteFyProductByProductId(Long productId)
    {
        return fyProductMapper.deleteFyProductByProductId(productId);
    }

    @Override
    public int deleteFyProductByProductIds(Long[] productIds)
    {
        return fyProductMapper.deleteFyProductByProductIds(productIds);
    }
}
