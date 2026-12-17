package com.ruoyi.feiying.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Identity uniqueness is enforced by both database unique keys. */
public interface WechatBindingMapper
{
    @Select("select member_id from fy_member_wechat where app_id = #{appId} and open_id = #{openId}")
    Long memberForWechat(@Param("appId") String appId, @Param("openId") String openId);

    @Select("select open_id from fy_member_wechat where app_id = #{appId} and member_id = #{memberId}")
    String wechatForMember(@Param("appId") String appId, @Param("memberId") Long memberId);

    @Insert("insert into fy_member_wechat (member_id, app_id, open_id, union_id, create_time) "
            + "values (#{memberId}, #{appId}, #{openId}, #{unionId}, sysdate())")
    int insert(@Param("memberId") Long memberId, @Param("appId") String appId,
               @Param("openId") String openId, @Param("unionId") String unionId);
}
