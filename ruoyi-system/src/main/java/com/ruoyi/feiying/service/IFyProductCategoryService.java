package com.ruoyi.feiying.service;

import java.util.List;
import com.ruoyi.feiying.domain.FyProductCategory;

/**
 * 商品分类Service接口
 *
 * @author feiying
 */
public interface IFyProductCategoryService
{
    /**
     * 查询商品分类列表
     */
    public List<FyProductCategory> selectFyProductCategoryList(FyProductCategory fyProductCategory);

    /**
     * 查询商品分类
     */
    public FyProductCategory selectFyProductCategoryByCategoryId(Long categoryId);

    /**
     * 新增商品分类
     */
    public int insertFyProductCategory(FyProductCategory fyProductCategory);

    /**
     * 修改商品分类
     */
    public int updateFyProductCategory(FyProductCategory fyProductCategory);

    /**
     * 删除商品分类
     */
    public int deleteFyProductCategoryByCategoryId(Long categoryId);

    /**
     * 批量删除商品分类
     */
    public int deleteFyProductCategoryByCategoryIds(Long[] categoryIds);
}
