package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import com.ruoyi.feiying.domain.vo.AppActivityVo;

/** Live aggregates, kept separate from editable legacy activity counters. */
@Service
public class ActivityReputation {
    // Completion evidence survives subsequent payment/refund state changes.
    static final String COMPLETED_BOOKING = "(b.status='COMPLETED' or (b.status in ('REFUNDING','REFUNDED') and exists (select 1 from fy_trip_completed_booking c where c.booking_id=b.id and c.trip_id=b.trip_id and c.member_id=b.member_id)))";
    private final OperationsStore db;
    public ActivityReputation(OperationsStore db) { this.db = db; }

    public void enrich(List<AppActivityVo> activities) {
        if (activities.isEmpty()) return;
        Map<Long,AppActivityVo> byId = activities.stream().collect(Collectors.toMap(AppActivityVo::getActivityId, a -> a));
        Object[] ids = byId.keySet().toArray();
        String placeholders = String.join(",", Collections.nCopies(ids.length, "?"));
        for (AppActivityVo a : activities) {
            a.setCompletedPeople(0L); a.setRecentPaidPeople(0L);
            a.setRating(null); a.setCommentCount(0); a.setFavoriteCount(0L);
        }
        for (Map<String,Object> row : db.list("select target_id,count(distinct member_id) total from fy_favorite where target_type='activity' and target_id in ("+placeholders+") group by target_id", ids))
            byId.get(number(row,"target_id")).setFavoriteCount(number(row,"total"));
        // Aggregate bookings separately from reviews so one booking's participants are never multiplied.
        for (Map<String,Object> row : db.list("select t.activity_id,sum(b.people) total from fy_trip_booking b join fy_trip t on t.id=b.trip_id where t.activity_id in ("+placeholders+") and "+COMPLETED_BOOKING+" and t.status='COMPLETED' group by t.activity_id", ids))
            byId.get(number(row,"activity_id")).setCompletedPeople(number(row,"total"));
        for (Map<String,Object> row : db.list("select activity_id,sum(people_num) total from fy_signup where activity_id in ("+placeholders+") and signup_status='已完成' and del_flag='0' group by activity_id", ids)) {
            AppActivityVo a = byId.get(number(row,"activity_id"));
            a.setCompletedPeople(a.getCompletedPeople()+number(row,"total"));
        }
        // Moderation hides public text only; it must not improve a route's rating by hiding low scores.
        for (Map<String,Object> row : db.list("select t.activity_id,count(*) total,avg((r.experience_score+r.service_score+r.skill_score)/3.0) rating from fy_trip_review r join fy_trip_booking b on b.id=r.booking_id and b.trip_id=r.trip_id and b.member_id=r.member_id join fy_trip t on t.id=b.trip_id where t.activity_id in ("+placeholders+") and "+COMPLETED_BOOKING+" and t.status='COMPLETED' and r.experience_score between 1 and 5 and r.service_score between 1 and 5 and r.skill_score between 1 and 5 group by t.activity_id", ids)) {
            AppActivityVo a = byId.get(number(row,"activity_id"));
            a.setCommentCount(Math.toIntExact(number(row,"total")));
            a.setRating(new BigDecimal(row.get("rating").toString()).setScale(2,RoundingMode.HALF_UP));
        }
        List<Object> recentArgs = new ArrayList<>(Arrays.asList(ids));
        recentArgs.add(now().minusDays(30)); recentArgs.add(now());
        for (Map<String,Object> row : db.list("select t.activity_id,sum(b.people) total from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_business_payment p on p.kind='BOOKING' and p.business_id=b.id where t.activity_id in ("+placeholders+") and b.status in ('PAID','COMPLETED') and t.status in ('OPEN','FORMED','COMPLETED') and p.status='PAID' and p.paid_at>=? and p.paid_at<=? group by t.activity_id", recentArgs.toArray()))
            byId.get(number(row,"activity_id")).setRecentPaidPeople(number(row,"total"));
        for (Map<String,Object> row : db.list("select s.activity_id,sum(s.people_num) total from fy_signup s join fy_business_payment p on p.kind='SIGNUP' and p.business_id=s.signup_id where s.activity_id in ("+placeholders+") and s.signup_status in ('进行中','已完成') and s.del_flag='0' and p.status='PAID' and p.paid_at>=? and p.paid_at<=? group by s.activity_id", recentArgs.toArray())) {
            AppActivityVo a = byId.get(number(row,"activity_id"));
            a.setRecentPaidPeople(a.getRecentPaidPeople()+number(row,"total"));
        }
    }

    /** Bookable first; positive featured positions precede automatic (zero) recommendations. */
    public static void sortRecommendations(List<AppActivityVo> activities) {
        activities.sort(Comparator.comparing(AppActivityVo::getBookable).reversed()
            .thenComparing(a -> !"Y".equals(a.getIsFeatured()))
            .thenComparing(a -> !manualPosition(a))
            .thenComparingInt(a -> manualPosition(a) ? a.getOrderNum() : Integer.MAX_VALUE)
            .thenComparingDouble(a -> manualPosition(a) ? 0 : -score(a))
            .thenComparing(a -> a.getOrderNum()==null ? 0 : a.getOrderNum())
            .thenComparing(AppActivityVo::getActivityId));
    }

    private static boolean manualPosition(AppActivityVo a) {
        return "Y".equals(a.getIsFeatured()) && a.getOrderNum()!=null && a.getOrderNum()>0;
    }

    static double score(AppActivityVo a) {
        int n = a.getCommentCount()==null ? 0 : a.getCommentCount();
        double rating = a.getRating()==null ? 0 : a.getRating().doubleValue();
        // Ten neutral prior votes stabilize small samples. This adjusted score is never displayed.
        double quality = (n*rating+10*3.5)/(n+10.0);
        return 2*Math.log1p(a.getRecentPaidPeople())+quality;
    }
}
