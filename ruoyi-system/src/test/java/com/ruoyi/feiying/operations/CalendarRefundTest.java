package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.Map;
class CalendarRefundTest {
 @Test void exactNaturalDayBoundariesMatchSeptemberExample(){
  Map<String,Object> rules=map("refund_fee_mode","CALENDAR_DAYS_V1");
  LocalDateTime departure=LocalDateTime.parse("2026-09-10T09:00:00");
  String[] times={"2026-09-07T23:59:59","2026-09-08T00:00:00","2026-09-08T23:59:59","2026-09-09T00:00:00","2026-09-09T23:59:59","2026-09-10T00:00:00"};
  long[] fees={0,40000,40000,60000,60000,100000};
  for(int i=0;i<times.length;i++)assertEquals(fees[i],TripRules.refundFee(rules,100000,departure,LocalDateTime.parse(times[i])),times[i]);
 }
 @Test void yearBoundaryAndFractionalCents(){
  assertEquals(40,TripRules.refundFee(map("refund_fee_mode","CALENDAR_DAYS_V1"),101,LocalDateTime.parse("2027-01-01T09:00:00"),LocalDateTime.parse("2026-12-30T23:59:59")));
 }
 @Test void oldOrdersStillUseFixedFee(){
  assertEquals(1234,TripRules.refundFee(map("refund_fee_bps",1234),10000,now(),now().minusDays(9)));
  assertEquals("FIXED",TripRules.normalize(map()).get("refund_fee_mode"));
 }
 @Test void calendarTermsCannotDisagreeWithCalculation(){
  Map<String,Object> r=TripRules.normalize(map("refund_fee_mode","CALENDAR_DAYS_V1","refund_policy","任意说明","refund_enabled",true,"refund_sla_hours",24,"refund_fee_bps",9000));
  assertEquals(TripRules.CALENDAR_POLICY,r.get("refund_policy"));assertEquals(0,number(r,"refund_before_hours"));assertEquals(0,number(r,"refund_fee_bps"));
 }
 @Test void newBookingFreezesDeparture(){
  Map<String,Object> trip=map("drive_cents",10000,"ride_cents",10000,"start_at","2026-09-10 09:00:00","rules_json",json(map("refund_fee_mode","CALENDAR_DAYS_V1")));
  Map<String,Object> r=TripRules.bookingRules(trip);trip.put("start_at","2026-09-20 09:00:00");
  assertEquals(LocalDateTime.parse("2026-09-10T09:00:00"),TripRules.refundDeparture(r,trip));
 }
}