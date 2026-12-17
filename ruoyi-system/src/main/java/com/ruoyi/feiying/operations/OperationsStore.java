package com.ruoyi.feiying.operations;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import com.ruoyi.common.exception.ServiceException;

/** SQL stays in service source; no SQL fragments or identifiers are accepted from clients. */
@Repository
public class OperationsStore {
    private final JdbcTemplate jdbc;
    public OperationsStore(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public List<Map<String,Object>> list(String sql,Object...args) {
        return jdbc.query(sql,(rs,index)->{
            Map<String,Object> row=new LinkedHashMap<>();java.sql.ResultSetMetaData meta=rs.getMetaData();
            for(int i=1;i<=meta.getColumnCount();i++){
                int type=meta.getColumnType(i);
                // Business datetimes are Beijing wall-clock values, independent of the host JVM timezone.
                Object value=type==java.sql.Types.TIMESTAMP?rs.getObject(i,java.time.LocalDateTime.class):rs.getObject(i);
                row.put(meta.getColumnLabel(i),value);
            }return row;
        },args);
    }
    public Map<String,Object> one(String sql,Object...args) {
        List<Map<String,Object>> rows=list(sql,args); return rows.isEmpty()?null:rows.get(0);
    }
    public Map<String,Object> required(String sql,Object...args) {
        Map<String,Object> row=one(sql,args); if(row==null) throw new ServiceException("记录不存在或无权访问",404); return row;
    }
    public int update(String sql,Object...args) { return jdbc.update(sql,args); }
    public long insert(String sql,Object...args) {
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        jdbc.update(c->{ PreparedStatement s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);return s; },key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
    public long count(String sql,Object...args) { Long n=jdbc.queryForObject(sql,args,Long.class);return n==null?0:n; }
}
