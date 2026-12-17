package com.ruoyi.feiying.util;

import java.sql.*;
import java.util.List;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import com.alibaba.fastjson2.JSON;
import com.ruoyi.feiying.domain.ContentBlock;

public class ContentBlocksTypeHandler extends BaseTypeHandler<List<ContentBlock>> {
    @Override public void setNonNullParameter(PreparedStatement ps, int i, List<ContentBlock> value, JdbcType type) throws SQLException {
        ps.setString(i, JSON.toJSONString(value));
    }
    private List<ContentBlock> parse(String value) {
        return value == null || value.trim().isEmpty() ? null : JSON.parseArray(value, ContentBlock.class);
    }
    @Override public List<ContentBlock> getNullableResult(ResultSet rs, String column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<ContentBlock> getNullableResult(ResultSet rs, int column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<ContentBlock> getNullableResult(CallableStatement cs, int column) throws SQLException { return parse(cs.getString(column)); }
}
