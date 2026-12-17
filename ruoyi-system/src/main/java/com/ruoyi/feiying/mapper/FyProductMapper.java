package com.ruoyi.feiying.mapper;

import java.util.List;
import com.ruoyi.feiying.domain.FyProduct;

/**
 * 越野装备商品Mapper接口
 *
 * @author feiying
 */
public interface FyProductMapper
{
    @org.apache.ibatis.annotations.Update("update fy_product set category = #{newLabel} where category = #{oldLabel}")
    int renameCategory(@org.apache.ibatis.annotations.Param("oldLabel") String oldLabel,
            @org.apache.ibatis.annotations.Param("newLabel") String newLabel);

    @org.apache.ibatis.annotations.Select("select count(*) from fy_product where category = #{label} and del_flag = '0'")
    int countCategoryProducts(String label);
    /**
     * 查询越野装备商品列表
     */
    public List<FyProduct> selectFyProductList(FyProduct fyProduct);

    /**
     * 查询越野装备商品
     */
    public FyProduct selectFyProductByProductId(Long productId);

    /**
     * 新增越野装备商品
     */
    public int insertFyProduct(FyProduct fyProduct);

    /**
     * 修改越野装备商品
     */
    public int updateFyProduct(FyProduct fyProduct);

    /**
     * 删除越野装备商品
     */
    public int deleteFyProductByProductId(Long productId);

    /**
     * 批量删除越野装备商品
     */
    public int deleteFyProductByProductIds(Long[] productIds);
}
