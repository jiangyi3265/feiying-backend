package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.LocalDate;
import java.util.*;

/** Versioned rules are fixed once a trip has bookings. Money is always integer cents. */
public final class TripRules {
    static final String NEW_BOOKING_REFERRAL_BPS = "new_booking_referral_bps";
    static final String APPROVED_COMPLETION_JOIN =
        " left join fy_trip_completion c on c.trip_id=t.id and c.status='APPROVED' ";
    public static final String CALENDAR_REFUND = "CALENDAR_DAYS_V1";
    public static final String CALENDAR_POLICY = "【退订活动】按北京时间自然日和成功取消报名时间计算，以订单实付金额为基数。活动不成行全额退款；出发前3天及更早取消不扣费；前2天扣40%；前1天扣60%；出发当天因个人原因退出或未按时到达集合地点不退费。例：9月10日出发，9月7日及之前全退，9月8日退60%，9月9日退40%，9月10日不退。改期按上述退出规则结算，重新报名另行办理。因生病、受伤、交通延误、证件丢失、工作、亲友等个人或第三方原因无法出行，按上述规则扣费。成功取消后再申请退款，扣费档位不随申请时间变化。";
    private TripRules() {}
    public static boolean calendarRefund(Map<String,Object> rules) { return CALENDAR_REFUND.equals(text(rules,"refund_fee_mode")); }
    public static long refundFee(Map<String,Object> rules,long paid,java.time.LocalDateTime departure,java.time.LocalDateTime cancelled) {
        long bps=value(rules,"refund_fee_bps",0);
        if(calendarRefund(rules)) {
            long days=java.time.temporal.ChronoUnit.DAYS.between(cancelled.toLocalDate(),departure.toLocalDate());
            bps=days>=3?0:days==2?4000:days==1?6000:10000;
        }
        // Preserve the existing integer-cent convention: fractional fee cents round down.
        return Math.multiplyExact(paid,bps)/10000;
    }
    public static java.time.LocalDateTime refundDeparture(Map<String,Object> rules,Map<String,Object> trip) {
        return date(rules.getOrDefault("refund_departure_at",trip.get("start_at")));
    }
    public static Map<String,Object> read(Map<String,Object> trip) {
        return text(trip,"rules_json").isEmpty()?new LinkedHashMap<>():object(text(trip,"rules_json"));
    }
    static Map<String,Object> settingsForNewBookings(Map<String,Object> trip) {
        Map<String,Object> rules=read(trip);
        if(rules.containsKey(NEW_BOOKING_REFERRAL_BPS)) {
            rules.put("referral_bps",rules.get(NEW_BOOKING_REFERRAL_BPS));
            rules.put("referral_fixed_cents",0);
        }
        return rules;
    }
    static Map<String,Object> referralRulesForBooking(Map<String,Object> tripRules,Map<String,Object> booking) {
        // Older orders retain the trip's original terms, including previously approved rate changes.
        if(!tripRules.containsKey(NEW_BOOKING_REFERRAL_BPS)||text(booking,"rules_snapshot").isEmpty())return tripRules;
        Map<String,Object> snapshot=object(text(booking,"rules_snapshot"));
        if(!snapshot.containsKey(NEW_BOOKING_REFERRAL_BPS))return tripRules;
        // A percentage selected on a legacy coupon trip applies to new orders as a cash commission.
        snapshot.put("version",Math.max(2,value(snapshot,"version",1)));
        return snapshot;
    }
    public static long value(Map<String,Object> rules,String key,long fallback) {
        return rules.get(key)==null?fallback:number(rules,key);
    }
    public static Map<String,Object> normalize(Map<String,Object> body) {
        Map<String,Object> r=new LinkedHashMap<>();
        String quotaMode=text(body,"quota_mode");
        if(quotaMode.isEmpty())quotaMode="SHARED";
        check(Arrays.asList("SHARED","SPLIT").contains(quotaMode),"请选择名额设置方式");
        r.put("quota_mode",quotaMode);
        if("SPLIT".equals(quotaMode)){
            long drive=ranged(body,"drive_capacity",0,10000),ride=ranged(body,"ride_capacity",0,10000);
            check(drive+ride>0&&drive+ride==number(body,"capacity"),"自驾与拼车名额之和须等于总人数上限");
            r.put("drive_capacity",drive);r.put("ride_capacity",ride);
        }
        r.put("child_bps",5000);
        r.put("child_pricing","MAX_ADULT_HALF");
        r.put("referral_bps",rangedOr(body,"referral_bps",0,10000,100));
        r.put("refund_fee_bps",rangedOr(body,"refund_fee_bps",0,10000,0));
        for(String key:Arrays.asList("referral_delay_hours","review_delay_hours","refund_before_hours","refund_sla_hours"))
            r.put(key,rangedOr(body,key,0,8760,0));
        r.put("referral_fixed_cents",rangedOr(body,"referral_fixed_cents",0,10000000,0));
        r.put("child_age",rangedOr(body,"child_age",1,18,12));
        r.put("refund_enabled",flag(body,"refund_enabled"));r.put("review_manual",flag(body,"review_manual"));
        r.put("cancel_separate",true);
        r.put("cancel_enabled",body.containsKey("cancel_enabled")?flag(body,"cancel_enabled"):flag(body,"refund_enabled"));
        r.put("cancel_before_hours",rangedOr(body,"cancel_before_hours",0,8760,number(r,"refund_before_hours")));
        check(!flag(r,"refund_enabled")||flag(r,"cancel_enabled"),"开启退款申请前，请先开放取消报名");
        r.put("refund_policy",string(body,"refund_policy",0,2000));

        setGatherLocation(r,body);
        String mode=text(body,"refund_fee_mode");if(mode.isEmpty())mode="FIXED";
        check(Arrays.asList("FIXED",CALENDAR_REFUND).contains(mode),"退款计费方式不支持");r.put("refund_fee_mode",mode);
        if(calendarRefund(r)) {
            r.put("cancel_before_hours",0);r.put("refund_before_hours",0);r.put("refund_fee_bps",0);
            r.put("refund_policy",CALENDAR_POLICY);
        }
        if(flag(r,"refund_enabled"))check(!text(r,"refund_policy").isEmpty()&&number(r,"refund_sla_hours")>0,"启用退款须填写规则说明和处理时限");
        r.put("version",4);return r;
    }
    static void setGatherLocation(Map<String,Object> rules, Map<String,Object> body) {
        rules.put("gather_name", string(body,"gather_name",0,200));
        rules.put("gather_address", string(body,"gather_address",0,500));
        rules.put("gather_lat", coordinate(body,"gather_lat",90));
        rules.put("gather_lng", coordinate(body,"gather_lng",180));
        check((rules.get("gather_lat")==null)==(rules.get("gather_lng")==null),"请同时填写集合点经纬度");
        if(rules.get("gather_lat")!=null) check(!text(rules,"gather_name").isEmpty(),"定位须填写集合点名称");
    }
    private static long rangedOr(Map<String,Object> b,String k,long min,long max,long fallback){return b.get(k)==null?fallback:ranged(b,k,min,max);}
    public static long modeCapacity(Map<String,Object> trip,String mode){
        check(Arrays.asList("DRIVE","RIDE").contains(mode),"请选择自驾或拼车");
        Map<String,Object> rules=read(trip);
        return "SPLIT".equals(text(rules,"quota_mode"))?number(rules,"DRIVE".equals(mode)?"drive_capacity":"ride_capacity"):number(trip,"capacity");
    }
    public static void requireCapacity(Map<String,Object> trip,String mode,long people,long totalOccupied,long modeOccupied){
        check(people>0&&totalOccupied+people<=number(trip,"capacity"),"剩余总名额不足");
        check(modeOccupied+people<=modeCapacity(trip,mode),"DRIVE".equals(mode)?"自驾剩余名额不足":"拼车剩余名额不足");
    }
    public static Double coordinate(Map<String,Object> b,String key,int bound){
        if(text(b,key).isEmpty())return null;
        try{double n=Double.parseDouble(text(b,key));check(Double.isFinite(n)&&Math.abs(n)<=bound,"经纬度超出范围");return n;}
        catch(NumberFormatException e){throw new com.ruoyi.common.exception.ServiceException("经纬度格式错误");}
    }
    public static long childPrice(Map<String,Object> trip){
        long highest=Math.max(number(trip,"drive_cents"),number(trip,"ride_cents"));
        return highest/2+highest%2;
    }
    public static Map<String,Object> bookingRules(Map<String,Object> trip){
        Map<String,Object> rules=settingsForNewBookings(trip);
        rules.put("child_bps",5000);rules.put("child_pricing","MAX_ADULT_HALF");
        rules.put("child_price_cents",childPrice(trip));if(calendarRefund(rules))rules.put("refund_departure_at",text(trip,"start_at"));return rules;
    }
    public static long gross(long unit,List<Map<String,Object>> people,Map<String,Object> trip){
        return gross(unit,people,trip,read(trip),childPrice(trip));
    }
    /** Editing an existing unpaid order retains its original pricing snapshot. */
    public static long grossForBooking(long unit,List<Map<String,Object>> people,Map<String,Object> trip,Map<String,Object> rules){
        long child=rules.containsKey("child_price_cents")?number(rules,"child_price_cents"):(unit*value(rules,"child_bps",10000)+5000)/10000;
        return gross(unit,people,trip,rules,child);
    }
    private static long gross(long unit,List<Map<String,Object>> people,Map<String,Object> trip,Map<String,Object> rules,long childPrice){
        long total=0;
        LocalDate departure=date(trip.get("start_at")).toLocalDate();
        for(Map<String,Object> p:people){LocalDate birth=LocalDate.parse(text(p,"birthday"));check(!birth.isAfter(departure),"参加人生日不能晚于出发日期");
            boolean child=departure.isBefore(birth.plusYears(value(rules,"child_age",12)));
            long cents=child?childPrice:unit;
            p.put("child",child);p.put("price_cents",cents);total=Math.addExact(total,cents);
        }return total;
    }
}
