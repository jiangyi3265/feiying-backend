package com.ruoyi.feiying.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;
import com.ruoyi.feiying.domain.dto.FootprintRequest;

public interface FootprintMapper {
    String FIELDS="footprint_id footprintId,title,content,image,status,version,date_format(create_time,'%Y-%m-%d %H:%i') recordedAt";
    @Select("select " + FIELDS + " from fy_activity_footprint where activity_id=#{activity} and del_flag='0' and (#{published}=false or status='0') order by footprint_id desc limit #{offset},#{size}")
    List<Map<String,Object>> list(@Param("activity") Long activity,@Param("published") boolean published,@Param("offset") int offset,@Param("size") int size);
    @Select("select count(*) from fy_activity_footprint where activity_id=#{activity} and del_flag='0' and (#{published}=false or status='0')")
    long count(@Param("activity") Long activity,@Param("published") boolean published);
    @Select("select " + FIELDS + ",del_flag delFlag from fy_activity_footprint where activity_id=#{activity} and request_id=#{key}")
    Map<String,Object> byRequest(@Param("activity") Long activity,@Param("key") String key);
    @Insert("insert into fy_activity_footprint(activity_id,request_id,title,content,image,status,create_by,update_by) values(#{activity},#{body.requestId},#{body.title},#{body.content},#{body.image},#{body.status},#{operator},#{operator})")
    int create(@Param("activity") Long activity,@Param("body") FootprintRequest body,@Param("operator") String operator);
    @Update("update fy_activity_footprint set title=#{body.title},content=#{body.content},image=#{body.image},status=#{body.status},version=version+1,update_by=#{operator},update_time=now() where activity_id=#{activity} and footprint_id=#{id} and del_flag='0' and version=#{body.version}")
    int update(@Param("activity") Long activity,@Param("id") Long id,@Param("body") FootprintRequest body,@Param("operator") String operator);
    @Update("update fy_activity_footprint set del_flag='2',version=version+1,update_by=#{operator},update_time=now() where activity_id=#{activity} and footprint_id=#{id} and del_flag='0' and version=#{version}")
    int remove(@Param("activity") Long activity,@Param("id") Long id,@Param("version") int version,@Param("operator") String operator);
}
