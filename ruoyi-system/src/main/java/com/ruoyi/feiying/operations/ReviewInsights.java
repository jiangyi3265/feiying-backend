package com.ruoyi.feiying.operations;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;

/** Uses the same completed-booking eligibility as ActivityReputation. Imports never enter this query. */
@Service
@Transactional(readOnly=true)
public class ReviewInsights {
    private final OperationsStore db;
    private static final String FROM = " from fy_trip_review r join fy_trip_booking b on b.id=r.booking_id and b.trip_id=r.trip_id and b.member_id=r.member_id join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id";
    private static final String VALID = ActivityReputation.COMPLETED_BOOKING+" and t.status='COMPLETED' and r.experience_score between 1 and 5 and r.service_score between 1 and 5 and r.skill_score between 1 and 5";
    private static final String AGG = "count(*) review_count,avg((r.experience_score+r.service_score+r.skill_score)/3.0) rating,avg(r.experience_score) experience_score,avg(r.service_score) service_score,avg(r.skill_score) skill_score";
    public ReviewInsights(OperationsStore db) { this.db=db; }

    private Map<String,Object> rounded(Map<String,Object> row) {
        for(String key:Arrays.asList("rating","experience_score","service_score","skill_score"))
            if(row.get(key)!=null)row.put(key,new BigDecimal(row.get(key).toString()).setScale(2,RoundingMode.HALF_UP));
        return row;
    }
    private Map<String,Object> summary(String where,Object...args) {
        Map<String,Object> result=rounded(db.one("select "+AGG+FROM+" where "+where,args));
        long total=((Number)result.get("review_count")).longValue();
        Map<Integer,Long> counts=new HashMap<>();
        for(Map<String,Object> row:db.list("select floor((r.experience_score+r.service_score+r.skill_score)/3.0+0.5) stars,count(*) total"+FROM+" where "+where+" group by floor((r.experience_score+r.service_score+r.skill_score)/3.0+0.5)",args))
            counts.put(((Number)row.get("stars")).intValue(),((Number)row.get("total")).longValue());
        List<Map<String,Object>> distribution=new ArrayList<>();
        for(int n=5;n>=1;n--){Map<String,Object> item=new LinkedHashMap<>();long count=counts.getOrDefault(n,0L);item.put("stars",n);item.put("count",count);item.put("percentage",total==0?BigDecimal.ZERO:BigDecimal.valueOf(count*100.0/total).setScale(2,RoundingMode.HALF_UP));distribution.add(item);}
        result.put("distribution",distribution);return result;
    }
    public Map<String,Object> published(long activity,long before) {
        if(activity<=0||before<0)throw new ServiceException("请选择有效路线");
        String where=VALID+" and a.status='0' and a.del_flag='0' and t.activity_id=?";
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("summary",summary(where,activity));
        result.put("visible_count",db.count("select count(*)"+FROM+" where "+where+" and r.visible=true and r.deleted=false",activity));
        List<Map<String,Object>> rows=db.list("select r.id,r.experience_score,r.service_score,r.skill_score,r.content,r.create_time,t.start_at travel_date,l.name leader_name"+FROM+" left join fy_leader l on l.member_id=r.leader_id where "+where+" and r.visible=true and r.deleted=false and (?=0 or r.id<?) order by r.id desc limit 21",activity,before,before);
        boolean more=rows.size()>20;if(more)rows.remove(20);
        for(Map<String,Object> row:rows){row.put("display_name","匿名车友");Object date=row.get("travel_date");row.put("travel_date",date==null?"":date.toString().substring(0,10));}
        result.put("items",rows);result.put("has_more",more);result.put("next_before_id",more?rows.get(rows.size()-1).get("id"):null);return result;
    }
    public Map<String,Object> admin(long activity,long leader) {
        if(activity<0||leader<0)throw new ServiceException("筛选条件无效");
        String where=VALID+" and (?=0 or t.activity_id=?) and (?=0 or r.leader_id=?)";
        Object[] args={activity,activity,leader,leader};Map<String,Object> result=new LinkedHashMap<>();
        result.put("summary",summary(where,args));
        result.put("activities",db.list("select distinct a.activity_id,a.title"+FROM+" where "+VALID+" order by a.activity_id desc"));
        result.put("leaders",db.list("select distinct r.leader_id,l.name"+FROM+" left join fy_leader l on l.member_id=r.leader_id where "+VALID+" order by r.leader_id"));
        List<Map<String,Object>> trips=db.list("select t.id trip_id,t.activity_id,a.title,r.leader_id,l.name leader_name,t.start_at,"+AGG+FROM+" left join fy_leader l on l.member_id=r.leader_id where "+where+" group by t.id,t.activity_id,a.title,r.leader_id,l.name,t.start_at order by t.start_at desc,t.id desc limit 100",args);
        trips.forEach(this::rounded);result.put("trips",trips);
        result.put("follow_up",db.list("select r.id,t.id trip_id,a.title,l.name leader_name,t.start_at,r.experience_score,r.service_score,r.skill_score,r.content,r.visible,r.deleted"+FROM+" left join fy_leader l on l.member_id=r.leader_id where "+where+" and (r.experience_score<=3 or r.service_score<=3 or r.skill_score<=3) order by r.id desc limit 100",args));
        return result;
    }
}
