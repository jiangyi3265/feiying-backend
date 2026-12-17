package com.ruoyi.feiying.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 启动自检用：只读 information_schema，不碰业务数据。 */
public interface SchemaCheckMapper
{
    /** 列是否允许 NULL，返回 "YES"/"NO"；列不存在返回 null */
    @Select("select is_nullable from information_schema.columns "
            + "where table_schema = database() and table_name = #{table} and column_name = #{column}")
    String columnNullable(@Param("table") String table, @Param("column") String column);

    /** 列的默认值，没有默认值返回 null */
    @Select("select column_default from information_schema.columns "
            + "where table_schema = database() and table_name = #{table} and column_name = #{column}")
    String columnDefault(@Param("table") String table, @Param("column") String column);
}
