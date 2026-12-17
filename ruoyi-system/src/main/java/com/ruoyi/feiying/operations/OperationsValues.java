package com.ruoyi.feiying.operations;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;

public final class OperationsValues {
    private static final ObjectMapper JSON=new ObjectMapper();
    public static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private OperationsValues() {}
    public static void check(boolean condition,String message) { if(!condition)throw new ServiceException(message,409); }
    public static String text(Map<String,?> value,String key) { return Objects.toString(value.get(key),"").trim(); }
    public static String string(Map<String,?> value,String key,int min,int max) {
        String s=text(value,key);check(s.length()>=min&&s.length()<=max&&!s.chars().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'),key+"填写不完整或超出长度");return s;
    }
    public static long number(Map<String,?> value,String key) {
        try { return new BigDecimal(text(value,key)).longValueExact(); }
        catch(Exception e) { throw new ServiceException(key+"须为整数",400); }
    }
    public static long ranged(Map<String,?> v,String key,long min,long max) { long n=number(v,key);check(n>=min&&n<=max,key+"超出范围");return n; }
    public static boolean flag(Map<String,?> v,String key) { return Boolean.TRUE.equals(v.get(key))||"1".equals(text(v,key))||"true".equalsIgnoreCase(text(v,key)); }
    public static LocalDateTime now() { return LocalDateTime.now(ZONE); }
    public static LocalDateTime date(Object raw) {
        if(raw instanceof java.sql.Timestamp)return ((java.sql.Timestamp)raw).toLocalDateTime();
        if(raw instanceof LocalDateTime)return (LocalDateTime)raw;
        try{return LocalDateTime.parse(Objects.toString(raw,"").replace(' ','T'),DateTimeFormatter.ISO_LOCAL_DATE_TIME);}
        catch(Exception e){throw new ServiceException("请填写完整日期和时间",400);}
    }
    public static String json(Object value) { try{return JSON.writeValueAsString(value);}catch(Exception e){throw new ServiceException("资料格式错误");} }
    public static Map<String,Object> object(String value) { try{return JSON.readValue(value,new TypeReference<Map<String,Object>>(){});}catch(Exception e){throw new ServiceException("资料格式错误");} }
    public static List<Map<String,Object>> array(String value) { try{return JSON.readValue(value,new TypeReference<List<Map<String,Object>>>(){});}catch(Exception e){throw new ServiceException("资料格式错误");} }
    public static Map<String,Object> map(Object... pairs) { Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)m.put(pairs[i].toString(),pairs[i+1]);return m; }
    public static String no(String prefix) { return (prefix+UUID.randomUUID().toString().replace("-","")).substring(0,32); }
    public static long quote(long unit,int people,int discountBps,long coupon) {
        check(unit>=0&&unit<=100000000&&people>=1&&people<=8,"报名金额或人数不合法");
        check(discountBps>0&&discountBps<=10000&&coupon>=0,"优惠规则不合法");
        long gross=Math.multiplyExact(unit,people);
        // A selected coupon replaces the member discount, never stacks with another coupon.
        return coupon>0?Math.max(0,gross-coupon):(gross*discountBps+5000)/10000;
    }
}
