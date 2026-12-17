package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Materialize published date plans once, using an existing trip's commercial settings. */
@Service
public class TripForecastService {
    private final OperationsStore db;
    private final OperationsService operations;

    public TripForecastService(OperationsStore db, OperationsService operations) {
        this.db = db;
        this.operations = operations;
    }

    @Transactional
    public int synchronize(long activityId, Long preferredTripId, String actor) {
        // Manual trip creation, activity edits and this worker share this parent lock.
        Map<String,Object> activity = db.one("select * from fy_activity where activity_id=? for update", activityId);
        if (activity == null || !"0".equals(text(activity, "del_flag"))
            || !"0".equals(text(activity, "status")) || flag(activity, "recruit_closed_manually")) return 0;
        LocalDateTime current = now();
        List<LocalDate[]> dates = TripForecasts.dates(text(activity, "schedule_text"));
        dates.removeIf(range -> range[0].isBefore(current.toLocalDate()));
        if (dates.isEmpty()) return 0;

        Set<LocalDate> existing = new HashSet<>();
        for (Map<String,Object> trip : db.list("select start_at from fy_trip where activity_id=?", activityId)) {
            existing.add(date(trip.get("start_at")).toLocalDate());
        }
        dates.removeIf(range -> existing.contains(range[0]));
        if (dates.isEmpty()) return 0;

        Map<String,Object> template = preferredTripId == null ? null
            : db.one("select * from fy_trip where id=? and activity_id=?", preferredTripId, activityId);
        if (template == null) template = db.one("select * from fy_trip where activity_id=? order by start_at desc,id desc limit 1", activityId);
        check(template != null, "请先配置一期团期的价格、名额、集合点和时间，发布后将自动沿用设置生成后续预告团期");

        int created = 0;
        for (LocalDate[] range : dates) {
            Map<String,Object> period = TripForecasts.period(range, template);
            if (!date(period.get("deadline")).isAfter(current) || !existing.add(range[0])) continue;
            Map<String,Object> body = settings(template);
            body.putAll(period);
            operations.saveTrip(body, actor);
            created++;
        }
        if (created > 0) operations.audit(actor, "GENERATE_TRIP_FORECAST", activityId, "按已发布预告生成" + created + "期团期");
        return created;
    }

    private Map<String,Object> settings(Map<String,Object> template) {
        Map<String,Object> body = new LinkedHashMap<>();
        for (String key : Arrays.asList("activity_id", "leader_id", "min_people", "capacity",
            "drive_cents", "ride_cents", "manual_allowed", "settlement_bps", "advance_limit_cents",
            "review_reward_cents", "referral_coupon_cents", "referral_cash_cents", "coupon_days",
            "contract_text", "contract_file")) {
            body.put(key, template.get(key));
        }
        body.putAll(TripRules.settingsForNewBookings(template));
        // A rules document's format version is unrelated to the new trip's optimistic lock.
        body.remove("version");
        body.put("support", text(template, "support_json").isEmpty() ? Collections.emptyList() : array(text(template, "support_json")));
        return body;
    }
}
