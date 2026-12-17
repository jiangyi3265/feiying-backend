package com.ruoyi.feiying.service.impl;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.feiying.util.OperatorUtils;
import com.ruoyi.feiying.domain.FyProductCategory;
import com.ruoyi.feiying.mapper.FyProductCategoryMapper;
import com.ruoyi.feiying.service.IFyProductCategoryService;

/**
 * 商品分类Service业务层处理
 *
 * @author feiying
 */
@Service
public class FyProductCategoryServiceImpl implements IFyProductCategoryService
{
    @Autowired
    private com.ruoyi.feiying.service.BusinessValidator businessValidator;
    @Autowired
    private FyProductCategoryMapper fyProductCategoryMapper;

    @Autowired
    private com.ruoyi.feiying.mapper.FyProductMapper productMapper;

    private void validateLabel(FyProductCategory category)
    {
        if (category.getLabel() == null || category.getLabel().trim().isEmpty())
            throw new com.ruoyi.common.exception.ServiceException("分类名称不能为空");
        category.setLabel(category.getLabel().trim());
        for (FyProductCategory existing : fyProductCategoryMapper.selectFyProductCategoryList(new FyProductCategory()))
            if (category.getLabel().equals(existing.getLabel()) && !existing.getCategoryId().equals(category.getCategoryId()))
                throw new com.ruoyi.common.exception.ServiceException("分类名称已存在");
    }

    private void ensureUnused(Long id)
    {
        FyProductCategory category = fyProductCategoryMapper.selectFyProductCategoryByCategoryId(id);
        if (category != null && productMapper.countCategoryProducts(category.getLabel()) > 0)
            throw new com.ruoyi.common.exception.ServiceException("该分类仍有关联商品，请先迁移或删除商品");
    }

    @Override
    public List<FyProductCategory> selectFyProductCategoryList(FyProductCategory fyProductCategory)
    {
        return fyProductCategoryMapper.selectFyProductCategoryList(fyProductCategory);
    }

    @Override
    public FyProductCategory selectFyProductCategoryByCategoryId(Long categoryId)
    {
        return fyProductCategoryMapper.selectFyProductCategoryByCategoryId(categoryId);
    }

    @Override
    public int insertFyProductCategory(FyProductCategory fyProductCategory)
    {
        businessValidator.validate(fyProductCategory, true);
        validateLabel(fyProductCategory);
        fyProductCategory.setCreateBy(OperatorUtils.current());
        fyProductCategory.setCreateTime(DateUtils.getNowDate());
        return fyProductCategoryMapper.insertFyProductCategory(fyProductCategory);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public int updateFyProductCategory(FyProductCategory fyProductCategory)
    {
        businessValidator.validate(fyProductCategory, false);
        FyProductCategory previous = fyProductCategoryMapper.selectFyProductCategoryByCategoryId(fyProductCategory.getCategoryId());
        if (previous == null) throw new com.ruoyi.common.exception.ServiceException("分类不存在");
        if (fyProductCategory.getLabel() != null)
        {
            validateLabel(fyProductCategory);
            if (!previous.getLabel().equals(fyProductCategory.getLabel()))
                productMapper.renameCategory(previous.getLabel(), fyProductCategory.getLabel());
        }
        fyProductCategory.setUpdateBy(OperatorUtils.current());
        fyProductCategory.setUpdateTime(DateUtils.getNowDate());
        return fyProductCategoryMapper.updateFyProductCategory(fyProductCategory);
    }

    @Override
    public int deleteFyProductCategoryByCategoryId(Long categoryId)
    {
        ensureUnused(categoryId);
        return fyProductCategoryMapper.deleteFyProductCategoryByCategoryId(categoryId);
    }

    @Override
    public int deleteFyProductCategoryByCategoryIds(Long[] categoryIds)
    {
        for (Long id : categoryIds) ensureUnused(id);
        return fyProductCategoryMapper.deleteFyProductCategoryByCategoryIds(categoryIds);
    }
}
