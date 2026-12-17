package com.ruoyi.feiying.util;

import java.sql.*;
import java.util.*;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.ruoyi.feiying.domain.SignupCompanion;

public class SignupCompanionsTypeHandler extends BaseTypeHandler<List<SignupCompanion>>
{
    @Override public void setNonNullParameter(PreparedStatement ps, int i, List<SignupCompanion> value, JdbcType type) throws SQLException
    { ps.setString(i, serialize(value)); }
    /** Explicit storage allowlist: raw request-only IDs are never persisted. */
    public static String serialize(List<SignupCompanion> value)
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SignupCompanion person : value) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", person.getName()); row.put("relation", person.getRelation()); row.put("phone", person.getPhone());
            row.put("companionId", person.getCompanionId()); row.put("idCardCipher", person.getIdCardCipher());
            row.put("idCardLast4", person.getIdCardLast4()); row.put("birthday", person.getBirthday());
            row.put("identityConsentTime", person.getIdentityConsentTime()); rows.add(row);
        }
        return JSON.toJSONString(rows);
    }
    public static List<SignupCompanion> parse(String value)
    {
        if (value == null || value.trim().isEmpty()) return null;
        List<SignupCompanion> result = new ArrayList<>();
        for (JSONObject row : JSON.parseArray(value, JSONObject.class)) {
            SignupCompanion person = new SignupCompanion();
            person.setName(row.getString("name")); person.setRelation(row.getString("relation")); person.setPhone(row.getString("phone"));
            person.setCompanionId(row.getString("companionId")); person.setIdCardCipher(row.getString("idCardCipher"));
            person.setIdCardLast4(row.getString("idCardLast4")); person.setBirthday(row.getString("birthday"));
            person.setIdentityConsentTime(row.getLong("identityConsentTime")); result.add(person);
        }
        return result;
    }
    @Override public List<SignupCompanion> getNullableResult(ResultSet rs, String column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<SignupCompanion> getNullableResult(ResultSet rs, int column) throws SQLException { return parse(rs.getString(column)); }
    @Override public List<SignupCompanion> getNullableResult(CallableStatement cs, int column) throws SQLException { return parse(cs.getString(column)); }
}
