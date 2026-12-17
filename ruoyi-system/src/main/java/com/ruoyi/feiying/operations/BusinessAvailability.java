package com.ruoyi.feiying.operations;

import java.util.Map;
import static com.ruoyi.feiying.operations.OperationsValues.*;

/** Global business availability, identical for every client and account. Fail closed. */
public final class BusinessAvailability {
    private BusinessAvailability() {}
    public static boolean enabled(OperationsStore db, String key) {
        Map<String,Object> row=db.one("select config_value from fy_operations_config where config_key=?",key);
        return row!=null && "true".equals(text(row,"config_value"));
    }
    public static void requireMall(OperationsStore db) {
        check(enabled(db,"mallEnabled"),"商城暂未开放，已有订单与售后仍可查看");
    }
    public static void requireWithdrawal(OperationsStore db) {
        check(enabled(db,"withdrawalEnabled"),"提现暂未开放，余额与历史记录保留");
    }
    public static void requireActivities(OperationsStore db) {
        check(enabled(db,"activitiesEnabled"),"活动路线暂未开放");
    }
    public static void requireCommunity(OperationsStore db) {
        check(enabled(db,"communityEnabled"),"车友广场暂未开放");
    }
    public static void requirePublicAccess(OperationsStore db, String path, String method) {
        if(path.equals("/app/operations/community") || path.startsWith("/app/operations/community/"))
            requireCommunity(db);
        if(path.equals("/app/gather") || path.startsWith("/app/activity/")
            || path.equals("/app/operations/trips") || path.startsWith("/app/operations/trips/")
            || path.equals("/app/operations/reviews") || path.equals("/app/operations/review-insights")
            || path.equals("/app/operations/historical-reviews") || path.equals("/app/operations/official-shares")
            || path.startsWith("/app/operations/share/")
            || ("POST".equals(method) && (path.equals("/app/operations/bookings")
                || path.equals("/app/signup") || path.equals("/app/operations/leader/proposals")
                || path.matches("/app/operations/payments/(BOOKING|SIGNUP)/[0-9]+(/balance)?"))))
            requireActivities(db);
    }
}
