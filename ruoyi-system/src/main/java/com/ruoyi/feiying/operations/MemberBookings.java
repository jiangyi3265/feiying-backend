package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class MemberBookings {
    private final OperationsStore db;
    public MemberBookings(OperationsStore db){this.db=db;}
    public static final List<String> STATUSES=Arrays.asList("全部","待付款","进行中","待评价","已完成","退款中","已退款","已取消");
    private static final String TRIP_STATUS="case b.status when 'UNPAID' then '待付款' when 'PAID' then '进行中' when 'COMPLETED' then '已完成' when 'REFUNDING' then '退款中' when 'REFUNDED' then '已退款' else '已取消' end";
    private static final String LEGACY_ROWS="select 'LEGACY' source,s.signup_id id,s.signup_no booking_no,s.activity_name title,s.people_num people,s.amount,s.signup_status display_status,s.create_time,s.activity_id,s.vehicle_id,s.contact_name,s.phone,a.image,a.date_text from fy_signup s left join fy_activity a on a.activity_id=s.activity_id where s.member_id=? and s.del_flag='0'";
    private static final String TRIP_FROM=" from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id where b.member_id=?";
    private static final String TRIP_ROWS="select 'TRIP' source,b.id,b.booking_no,a.title,b.people,b.total_cents/100.0 amount,"+TRIP_STATUS+" display_status,b.create_time,t.activity_id,b.vehicle_id,b.contact_name,b.phone,a.image,a.date_text,t.start_at,coalesce(c.create_time,t.end_at) end_at,t.status trip_status,b.mode,case when exists(select 1 from fy_trip_review r where r.booking_id=b.id) then 1 else 0 end reviewed"
            +" from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id"+TripRules.APPROVED_COMPLETION_JOIN+"where b.member_id=?";
    public List<Map<String,Object>> list(long member,String status){
        db.required("select member_id from fy_member where member_id=? and status='0' and del_flag='0'",member);
        check(STATUSES.contains(status),"报名状态不支持");
        // Legacy and operations tables can have different MySQL collations.
        // Merge typed rows here instead of UNION-ing their text columns in SQL.
        List<Map<String,Object>> rows=new ArrayList<>();
        if ("待评价".equals(status)) {
            rows.addAll(db.list("select * from ("+TRIP_ROWS+") records where display_status='已完成' and reviewed=0",member));
        } else {
            for(String query:Arrays.asList(LEGACY_ROWS,TRIP_ROWS))
                rows.addAll(db.list("select * from ("+query+") records where (?='全部' or display_status=?)",member,status,status));
        }
        rows.sort(Comparator.<Map<String,Object>,java.time.LocalDateTime>comparing(row->row.get("create_time")==null?null:date(row.get("create_time")),Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Comparator.comparingLong((Map<String,Object> row)->number(row,"id")).reversed())
                .thenComparing(row->text(row,"source")));
        return rows;
    }
    public List<Map<String,Object>> metrics(long member){
        Map<String,Long> counts=new HashMap<>();
        for(String query:Arrays.asList(
                "select signup_status display_status,count(*) total from fy_signup where member_id=? and del_flag='0' group by signup_status",
                "select "+TRIP_STATUS+" display_status,count(*) total"+TRIP_FROM+" group by display_status"))
            for(Map<String,Object> row:db.list(query,member))counts.merge(text(row,"display_status"),number(row,"total"),Long::sum);
        long active=counts.getOrDefault("待付款",0L)+counts.getOrDefault("进行中",0L)+counts.getOrDefault("已完成",0L);
        return Arrays.asList(map("label","已报名","value",active),map("label","进行中","value",counts.getOrDefault("进行中",0L)),map("label","已完成","value",counts.getOrDefault("已完成",0L)));
    }
}
