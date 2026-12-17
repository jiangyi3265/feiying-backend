package com.ruoyi.feiying.operations;

import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;

class SignupOverviewTest {
    RegressionDatabase db; SignupOverview service;
    @BeforeEach void setup() {
        db = new RegressionDatabase(); service = new SignupOverview(db.store);
        db.schema(
            "create table fy_activity(activity_id bigint primary key,title varchar(200),del_flag varchar(1))",
            "create table fy_trip(id bigint primary key,activity_id bigint,start_at timestamp,end_at timestamp)",
            "create table fy_trip_completion(trip_id bigint primary key,status varchar(24),create_time timestamp)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,booking_no varchar(50),contact_name varchar(50),phone varchar(20),people int,mode varchar(16),total_cents bigint,status varchar(24),create_time timestamp,roster_cipher varchar(200))",
            "create table fy_signup(signup_id bigint primary key,activity_id bigint,activity_name varchar(200),people_num int,signup_status varchar(24),del_flag varchar(1),create_time timestamp)");
        db.jdbc.update("insert into fy_activity values(1,'深度穿越三江源：源头之地','0'),(2,'没有报名的活动','0'),(3,'历史路线','2')");
        for(int id=1;id<=3;id++) db.store.update("insert into fy_trip values(?,?,?,?)",id,id==3?2:1,"2026-11-20 00:00:00","2026-11-27 00:00:00");
    }
    void book(int id,int trip,String status,int people) {
        db.store.update("insert into fy_trip_booking values(?,?,?,'康测试','13800000001',?,'DRIVE',1680000,?,'2026-11-11 12:00:00','private-identity')",id,trip,"TB"+id,people,status);
    }
    @SuppressWarnings("unchecked") List<Map<String,Object>> rows(Map<String,Object> result) { return (List<Map<String,Object>>)result.get("rows"); }
    @Test void onlyRegisteredTripsAppearAndSameRouteDatesStaySeparate() {
        book(1,1,"PAID",2); book(2,1,"UNPAID",3); book(3,2,"CANCELLED",1);
        List<Map<String,Object>> rows = rows(service.activities("",1,10));
        assertEquals(2,rows.size()); assertEquals(2,number(service.activities("",1,10),"total"));
        Map<String,Object> first=rows.stream().filter(r->number(r,"group_id")==1).findFirst().get();
        assertEquals(2,number(first,"booking_count")); assertEquals(2,number(first,"paid_people"));
        assertTrue(rows.stream().noneMatch(r->number(r,"activity_id")==2));
    }
    @Test void activityListUsesApprovedCompletionSubmissionTime() {
        book(1,1,"COMPLETED",2);
        db.store.update("insert into fy_trip_completion values(1,'PENDING','2026-11-26 15:20:00')");
        assertEquals(27,date(rows(service.activities("",1,10)).get(0).get("end_at")).getDayOfMonth());
        db.store.update("update fy_trip_completion set status='APPROVED' where trip_id=1");
        assertEquals(date("2026-11-26 15:20:00"),date(rows(service.activities("",1,10)).get(0).get("end_at")));
    }
    @Test void legacyAndTripBookingsAreNotMergedOrLostIncludingRefundsAndRemovedRoutes() {
        book(1,1,"REFUNDED",1);
        db.jdbc.update("insert into fy_signup values(1,1,'曾用标题',2,'进行中','0','2026-11-10 00:00:00'),(2,3,'历史路线',3,'已退款','0','2026-11-09 00:00:00'),(3,2,'删除的报名',1,'进行中','2','2026-11-10 00:00:00')");
        List<Map<String,Object>> all=rows(service.activities("",1,10));
        assertEquals(3,all.size()); assertEquals(2,all.stream().filter(r->number(r,"activity_id")==1).count());
        assertEquals(0,number(all.get(0),"paid_people"));
        assertEquals(1,rows(service.activities("历史",1,10)).size());
        assertEquals(0,number(service.activities("删除的报名",1,10),"total"));
    }
    @Test void partialTitleSearchTrimsSpacesAndTreatsWildcardsLiterally() {
        book(1,1,"PAID",1);
        assertEquals(1,number(service.activities(" 三江源 ",1,10),"total"));
        assertEquals(0,number(service.activities("%",1,10),"total"));
        assertEquals(0,number(service.activities("' OR 1=1 --",1,10),"total"));
        assertEquals(1,number(service.activities("　",1,10),"total"));
    }
    @Test void searchAndPaginationApplyAcrossAllRecordsNotJustLatest500() {
        for(int id=4;id<=515;id++) {
            db.store.update("insert into fy_trip values(?,2,'2026-12-01 00:00:00','2026-12-02 00:00:00')",id);
            book(id,id,"CANCELLED",1);
        }
        book(1,1,"PAID",1);
        assertEquals(513,number(service.activities("",1,10),"total"));
        assertEquals(10,rows(service.activities("",2,10)).size());
        assertEquals(1,number(service.activities("三江源",1,10),"total"));
        assertEquals(1,number(rows(service.activities("",52,10)).get(2),"group_id"));
    }
    @Test void bookingSearchIsScopedAndDoesNotReturnPrivateIdentityOrOtherTrips() {
        book(1,1,"PAID",1); book(2,2,"PAID",1); book(3,1,"REFUNDED",2);
        assertEquals(2,number(service.bookings(1," 康 ",1,10),"total"));
        List<Map<String,Object>> result=rows(service.bookings(1,"TB1",1,10));
        assertEquals(1,result.size()); assertEquals(1,number(result.get(0),"id"));
        assertEquals(Set.of("id","booking_no","contact_name","phone","people","mode","total_cents","status","create_time"),result.get(0).keySet());
        assertEquals(2,number(service.bookings(1,"0001",1,10),"total"));
        assertEquals(1,rows(service.bookings(1,"",2,1)).size());
        assertThrows(com.ruoyi.common.exception.ServiceException.class,()->service.bookings(999,"",1,10));
    }
}
