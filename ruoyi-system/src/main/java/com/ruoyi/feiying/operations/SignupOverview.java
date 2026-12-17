package com.ruoyi.feiying.operations;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.ruoyi.feiying.operations.OperationsValues.*;

/** Read-only registration overview. Both booking systems keep their original records and actions. */
@Service
@Transactional(readOnly = true)
public class SignupOverview {
    private final OperationsStore db;
    public SignupOverview(OperationsStore db) { this.db = db; }

    private static final String ACTIVITIES =
        "select 'TRIP' source,t.id group_id,t.activity_id,a.title,t.start_at,coalesce(c.create_time,t.end_at) end_at," +
        "count(*) booking_count,sum(case when b.status in ('PAID','COMPLETED') then b.people else 0 end) paid_people,max(b.create_time) last_signup_at " +
        "from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id " +
        TripRules.APPROVED_COMPLETION_JOIN + "group by t.id,t.activity_id,a.title,t.start_at,t.end_at,c.create_time " +
        "union all " +
        "select 'LEGACY' source,s.activity_id group_id,s.activity_id,coalesce(a.title,max(s.activity_name)) title,null start_at,null end_at," +
        "count(*) booking_count,sum(case when s.signup_status in ('进行中','已完成') then s.people_num else 0 end) paid_people,max(s.create_time) last_signup_at " +
        "from fy_signup s left join fy_activity a on a.activity_id=s.activity_id where s.del_flag='0' " +
        "group by s.activity_id,a.title";

    public Map<String,Object> activities(String activityName, int pageNum, int pageSize) {
        String keyword = keyword(activityName);
        String from = " from (" + ACTIVITIES + ") registered where locate(?,title)>0";
        long total = db.count("select count(*)" + from, keyword);
        int size = pageSize(pageSize);
        List<Map<String,Object>> rows = db.list("select *" + from +
            " order by last_signup_at desc,source,group_id desc limit ? offset ?", keyword, size, offset(pageNum, size));
        return map("rows",rows,"total",total);
    }

    public Map<String,Object> bookings(long tripId, String search, int pageNum, int pageSize) {
        db.required("select id from fy_trip where id=?",tripId);
        String keyword = keyword(search);
        String from = " from fy_trip_booking where trip_id=? and (locate(?,contact_name)>0 or locate(?,phone)>0 or locate(?,booking_no)>0)";
        long total = db.count("select count(*)" + from,tripId,keyword,keyword,keyword);
        int size = pageSize(pageSize);
        // Explicit allowlist: no identity ciphertext, contract signatures, or credentials in list responses.
        List<Map<String,Object>> rows = db.list("select id,booking_no,contact_name,phone,people,mode,total_cents,status,create_time" + from +
            " order by id desc limit ? offset ?",tripId,keyword,keyword,keyword,size,offset(pageNum,size));
        return map("rows",rows,"total",total);
    }

    private String keyword(String value) {
        String result = value == null ? "" : value.strip();
        check(result.length() <= 200,"搜索内容不能超过200个字");
        return result;
    }
    private int pageSize(int size) { return Math.max(1,Math.min(size,100)); }
    private long offset(int page, int size) { return (Math.max(1L,page)-1)*size; }
}
