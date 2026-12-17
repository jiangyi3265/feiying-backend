package com.ruoyi.feiying.mapper;

import org.apache.ibatis.annotations.Select;

public interface BusinessIntegrityMapper
{
    @Select("select count(*) from fy_member where member_id=#{id} and del_flag='0'")
    int memberExists(Long id);
    @Select("select count(*) from fy_activity where activity_id=#{id} and del_flag='0'")
    int activityExists(Long id);
    @Select("select count(*) from fy_product where product_id=#{id} and del_flag='0'")
    int productExists(Long id);
    @Select("select count(*) from fy_product_category where label=#{label}")
    int categoryExists(String label);
    @Select("select (select count(*) from fy_shop_order where member_id=#{id}) + (select count(*) from fy_signup where member_id=#{id}) + (select count(*) from fy_withdraw where member_id=#{id}) + (select count(*) from fy_vehicle where member_id=#{id} and del_flag='0') + (select count(*) from fy_promotion_customer where member_id=#{id} and del_flag='0') + (select count(*) from fy_promotion_stat where member_id=#{id})")
    int memberReferences(Long id);
    @Select("select count(*) from fy_signup where vehicle_id=#{id} and del_flag='0'")
    int vehicleReferences(Long id);
}
