package com.ruoyi.feiying.util;

import java.sql.*;
import java.util.List;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import com.alibaba.fastjson2.JSON;

/** Ordered image paths stored as JSON, without delimiter ambiguity in URLs. */
public class ImageListTypeHandler extends BaseTypeHandler<List<String>> {
    @Override public void setNonNullParameter(PreparedStatement ps, int i, List<String> value, JdbcType type) throws SQLException {
        ps.setString(i, JSON.toJSONString(value));
    }
    private List<String> parse(String value) {
        return value == null || value.trim().isEmpty() ? java.util.Collections.emptyList() : JSON.parseArray(value, String.class);
    }
    @Override public List<String> getNullableResult(ResultSet rs, String column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<String> getNullableResult(ResultSet rs, int column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<String> getNullableResult(CallableStatement cs, int column) throws SQLException { return parse(cs.getString(column)); }
}
