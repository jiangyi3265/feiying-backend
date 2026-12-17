package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import java.time.LocalDate;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

@Service
public class PromotionInsights {
    private final OperationsStore db;
    public PromotionInsights(OperationsStore db){this.db=db;}
    public Map<String,Object> dashboard(long member){
        Map<String,Object> account=db.required("select earnings,withdrawable from fy_member where member_id=? and status='0' and del_flag='0'",member);
        long shares=db.count("select count(*) from fy_share_event where member_id=?",member);
        long visitors=db.count("select count(*) from (select visitor_id from fy_share_visit where referrer_id=? union select visitor_id from fy_invite_visit where referrer_id=?) visitors",member,member);
        long buyers=db.count("select count(distinct member_id) from fy_trip_booking where referrer_id=? and status in ('PAID','COMPLETED')",member);
        long reached=db.count("select count(distinct e.id) from fy_share_event e join fy_share_click c on c.share_id=e.id where e.member_id=?",member);
        List<String> dates=new ArrayList<>();List<Long> shareTrend=new ArrayList<>(),visitTrend=new ArrayList<>(),bookingTrend=new ArrayList<>();
        LocalDate today=now().toLocalDate();
        for(int i=6;i>=0;i--){LocalDate day=today.minusDays(i);dates.add(day.getMonthValue()+"/"+day.getDayOfMonth());Object start=day.atStartOfDay(),end=day.plusDays(1).atStartOfDay();
            shareTrend.add(db.count("select count(*) from fy_share_event where member_id=? and create_time>=? and create_time<?",member,start,end));
            visitTrend.add(db.count("select count(*) from (select visitor_id from fy_share_visit where referrer_id=? and create_time>=? and create_time<? union select visitor_id from fy_invite_visit where referrer_id=? and create_time>=? and create_time<?) v",member,start,end,member,start,end));
            bookingTrend.add(db.count("select count(*) from fy_trip_booking where referrer_id=? and status in ('PAID','COMPLETED') and create_time>=? and create_time<?",member,start,end));
        }
        List<Map<String,Object>> customers=new ArrayList<>();
        for(Map<String,Object> row:db.list("select b.id,b.member_id,b.booking_no,b.status,a.title,coalesce(sum(case when r.status='SUCCESS' then r.amount_cents else 0 end),0) paid_reward,coalesce(sum(case when r.status in ('PENDING','REVIEW') then r.amount_cents else 0 end),0) pending_reward from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id left join fy_reward_task r on r.booking_id=b.id and r.member_id=b.referrer_id and r.kind='REFERRAL' where b.referrer_id=? group by b.id,b.member_id,b.booking_no,b.status,a.title order by b.id desc limit 200",member)){
            String id=String.valueOf(row.get("member_id"));customers.add(map("customerId",row.get("id"),"customerName","会员尾号 "+id.substring(Math.max(0,id.length()-4)),"activityName",row.get("title"),"bookingNo",row.get("booking_no"),"orderStatus",row.get("status"),"commission",BigDecimal.valueOf(number(row,"paid_reward"),2),"pendingCommission",BigDecimal.valueOf(number(row,"pending_reward"),2),"settleStatus",number(row,"paid_reward")>0?"已结算":Arrays.asList("CANCELLED","REFUNDED","REFUNDING").contains(text(row,"status"))?"已取消":"待结算"));
        }
        return map("memberId",member,"earnings",account.get("earnings"),"withdrawable",account.get("withdrawable"),"metrics",Arrays.asList(map("label","累计分享","value",shares),map("label","邀请访客","value",visitors),map("label","报名转化","value",buyers)),"trend",map("分享",shareTrend,"访问",visitTrend,"报名",bookingTrend),"trendDates",dates,"customers",customers,"reachRate",percent(reached,shares),"conversionRate",percent(buyers,visitors),"stores",db.list("select id,name,city from fy_partner_store where enabled=true order by city,name"));
    }
    private BigDecimal percent(long value,long total){return total==0?BigDecimal.ZERO:BigDecimal.valueOf(value*100).divide(BigDecimal.valueOf(total),2,java.math.RoundingMode.HALF_UP);}
    public void click(long referrer,long visitor,long activity,String request){
        if(request==null||request.isEmpty())return;
        Map<String,Object> event=db.one("select id from fy_share_event where member_id=? and activity_id=? and request_id=?",referrer,activity,request);
        if(event!=null)db.update("insert ignore into fy_share_click(share_id,visitor_id) values(?,?)",event.get("id"),visitor);
    }
}
