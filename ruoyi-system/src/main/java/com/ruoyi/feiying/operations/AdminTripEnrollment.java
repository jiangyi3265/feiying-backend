package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Live enrollment limits are independent from immutable order prices and contracts. */
@Service
@Transactional
public class AdminTripEnrollment {
    private final OperationsStore db;private final OperationsService business;
    public AdminTripEnrollment(OperationsStore db,OperationsService business){this.db=db;this.business=business;}
    private String blocked(Map<String,Object> t){
        if(!Arrays.asList("OPEN","FORMED").contains(text(t,"status")))return "该团期已结束或关闭，不能调整报名人数。";
        if(!date(t.get("deadline")).isAfter(now()))return "该团期已截止报名，修改人数不能重新开放报名。";
        return "";
    }
    private Map<String,Object> occupied(long id){
        return db.required("select coalesce(sum(people),0) reserved_people,coalesce(sum(case when status='PAID' then people else 0 end),0) paid_people,coalesce(sum(case when mode='DRIVE' then people else 0 end),0) drive_reserved,coalesce(sum(case when mode='RIDE' then people else 0 end),0) ride_reserved from fy_trip_booking where trip_id=? and status in ('UNPAID','PAID','COMPLETED')",id);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> preview(long id){
        Map<String,Object> t=db.required("select * from fy_trip where id=?",id),rules=TripRules.read(t);
        String reason=blocked(t);
        Map<String,Object> result=map("id",id,"title",db.required("select title from fy_activity where activity_id=?",t.get("activity_id")).get("title"),"start_at",t.get("start_at"),"deadline",t.get("deadline"),"status",t.get("status"),"version",t.get("version"),"min_people",t.get("min_people"),"capacity",t.get("capacity"),"quota_mode","SPLIT".equals(text(rules,"quota_mode"))?"SPLIT":"SHARED","drive_capacity",rules.get("drive_capacity"),"ride_capacity",rules.get("ride_capacity"),"can_edit",reason.isEmpty(),"blocked_reason",reason);
        result.putAll(occupied(id));return result;
    }
    public Map<String,Object> update(long id,Map<String,Object> input,String actor){
        check(new HashSet<>(Arrays.asList("version","min_people","capacity","drive_capacity","ride_capacity","reason")).containsAll(input.keySet()),"这里只能调整成团人数和人数上限");
        String reason=string(input,"reason",2,200).trim();check(reason.length()>=2,"请填写调整原因");
        long version=integer(input,"version",0,Integer.MAX_VALUE),minimum=integer(input,"min_people",1,10000);
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",id);
        String unavailable=blocked(t);check(unavailable.isEmpty(),unavailable);
        check(version==number(t,"version"),"团期已被修改，请重新加载后核对");
        Map<String,Object> rules=TripRules.read(t),counts=occupied(id);
        long capacity;
        if("SPLIT".equals(text(rules,"quota_mode"))){
            long drive=integer(input,"drive_capacity",0,10000),ride=integer(input,"ride_capacity",0,10000);capacity=drive+ride;
            check(drive>=number(counts,"drive_reserved"),"自驾上限不能少于已付款及待付款占用人数");
            check(ride>=number(counts,"ride_reserved"),"拼车上限不能少于已付款及待付款占用人数");
            check(!input.containsKey("capacity")||integer(input,"capacity",1,10000)==capacity,"总人数须等于自驾和拼车上限之和");
            rules.put("drive_capacity",drive);rules.put("ride_capacity",ride);
        }else{
            check(!input.containsKey("drive_capacity")&&!input.containsKey("ride_capacity"),"当前团期共用总名额，请填写总人数上限");
            capacity=integer(input,"capacity",1,10000);
        }
        check(capacity>=minimum&&capacity<=10000,"人数上限须不少于成团人数，且不能超过10000人");
        check(capacity>=number(counts,"reserved_people"),"总人数上限不能少于已付款及待付款占用人数");
        Map<String,Object> oldRules=TripRules.read(t);
        String before=json(map("min_people",t.get("min_people"),"capacity",t.get("capacity"),"drive_capacity",oldRules.get("drive_capacity"),"ride_capacity",oldRules.get("ride_capacity")));
        check(db.update("update fy_trip set min_people=?,capacity=?,rules_json=?,version=version+1 where id=? and version=?",minimum,capacity,json(rules),id,version)==1,"团期已被修改，请重新核对");
        business.audit(actor,"ADJUST_TRIP_ENROLLMENT",id,"调整前="+before+"；成团人数="+minimum+"；总上限="+capacity+"；自驾上限="+rules.get("drive_capacity")+"；拼车上限="+rules.get("ride_capacity")+"；原因="+reason);
        // Never undo an existing formation. Lowering an open trip's threshold may form it now.
        if("OPEN".equals(text(t,"status")))business.form(id,null,null,false);
        return preview(id);
    }
    private long integer(Map<String,Object> body,String key,long min,long max){
        try{long value=new java.math.BigDecimal(String.valueOf(body.get(key))).longValueExact();check(value>=min&&value<=max,"请填写有效的"+(key.equals("version")?"团期版本":"整数人数"));return value;}
        catch(NumberFormatException|ArithmeticException error){throw new com.ruoyi.common.exception.ServiceException("请填写有效的整数人数");}
    }
}
