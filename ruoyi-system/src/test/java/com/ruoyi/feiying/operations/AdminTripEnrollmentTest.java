package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class AdminTripEnrollmentTest {
    RegressionDatabase db;OperationsService business;AdminTripEnrollment service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_trip_completion(trip_id bigint primary key,status varchar(24),create_time timestamp)",
            "create table fy_activity(activity_id bigint primary key,title varchar(200),image varchar(200),status varchar(1),del_flag varchar(1))",
            "create table fy_trip(id bigint primary key,activity_id bigint,leader_id bigint,status varchar(24),start_at timestamp,end_at timestamp,deadline timestamp,min_people int,capacity int,rules_json varchar(5000),version int default 0,formed_at timestamp,formed_by varchar(100),support_json varchar(100),drive_cents bigint,ride_cents bigint)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,people int,mode varchar(10),status varchar(24),rules_snapshot varchar(1000),total_cents bigint,contract_snapshot varchar(100))",
            "create table fy_operations_audit(actor varchar(50),action varchar(60),business_id bigint,detail varchar(2000))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(300),page varchar(200))");
        db.jdbc.update("insert into fy_activity values(1,'测试路线','','0','0')");
        db.jdbc.update("insert into fy_trip(id,activity_id,leader_id,status,start_at,end_at,deadline,min_people,capacity,rules_json,support_json,drive_cents,ride_cents) values(3,1,100,'OPEN',?,?,?,20,20,?,'[]',13800,23800)",now().plusDays(7),now().plusDays(8),now().plusDays(6),json(map("quota_mode","SHARED","refund_fee_bps",4000,"version",4,"gather_name","原集合点")));
        db.jdbc.update("insert into fy_trip_booking values(11,3,101,10,'DRIVE','PAID','original-rules',138000,'original-contract')");
        business=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));service=db.transactional(new AdminTripEnrollment(db.store,business));
    }
    Map<String,Object> body(int minimum,int capacity){return map("version",0,"min_people",minimum,"capacity",capacity,"reason","活动加开名额");}
    Map<String,Object> trip(){return db.store.required("select * from fy_trip where id=3");}
    @Test void activityEditorReturnsAvailabilityOfEachTripIncludingSplitQuotasAndExpiredDepartures() {
        db.schema("create table fy_leader(member_id bigint primary key,name varchar(100))");
        OperationsAdmin admin = new OperationsAdmin(db.store, business);
        db.jdbc.update("update fy_trip set status='FORMED',capacity=20,rules_json=? where id=3",
                json(map("quota_mode","SPLIT","drive_capacity",10,"ride_capacity",10)));
        assertEquals(true, admin.activityTrips(1L).get(0).get("can_book"));
        db.jdbc.update("insert into fy_trip_booking(id,trip_id,people,mode,status) values(12,3,10,'RIDE','UNPAID'),(13,3,8,'RIDE','CANCELLED')");
        Map<String,Object> full = admin.activityTrips(1L).get(0);
        assertEquals(3, number(full,"booking_count"));
        assertEquals(false, full.get("can_book"));
        assertEquals(business.trips(1L).get(0).get("can_book"), full.get("can_book"));
        db.jdbc.update("delete from fy_trip_booking where trip_id=3");
        Map<String,Object> empty = admin.activityTrips(1L).get(0);
        assertEquals(0, number(empty,"booking_count"));
        assertEquals(true, empty.get("can_book"));
        db.jdbc.update("update fy_trip set deadline=? where id=3", now().minusMinutes(1));
        assertEquals(false, admin.activityTrips(1L).get(0).get("can_book"));
        db.jdbc.update("update fy_trip set deadline=? where id=3", now().plusDays(1));
        db.jdbc.update("update fy_activity set status='1'");
        assertEquals(false, admin.activityTrips(1L).get(0).get("can_book"));
    }
    @Test void activityEditorShowsOnlyApprovedActualEndAndKeepsTheScheduleForCopies(){
        db.schema("create table fy_leader(member_id bigint primary key,name varchar(100))");
        OperationsAdmin admin=new OperationsAdmin(db.store,business);
        Object planned=trip().get("end_at");
        java.time.LocalDateTime submitted=now().minusHours(1).withNano(0);
        db.store.update("insert into fy_trip_completion values(3,'PENDING',?)",submitted);
        assertNull(admin.activityTrips(1).get(0).get("actual_end_at"));
        db.store.update("update fy_trip_completion set status='APPROVED'");
        db.store.update("update fy_trip set status='COMPLETED'");
        Map<String,Object> ended=admin.activityTrips(1).get(0);
        assertEquals(submitted,ended.get("actual_end_at"));
        assertEquals(planned,ended.get("end_at"));
        assertEquals(false,ended.get("can_adjust_referral"));
    }
    @Test void liveCommissionChangeValidatesRateDeadlineAndVersionAndShowsTheEffectiveRate(){
        db.schema("create table fy_leader(member_id bigint primary key,name varchar(100))");
        OperationsAdmin admin=db.transactional(new OperationsAdmin(db.store,business));
        assertThrows(ServiceException.class,()->admin.updateReferralRate(3,map("version",0,"referral_bps",10001),"staff"));
        assertThrows(ServiceException.class,()->admin.updateReferralRate(3,map("version",0,"referral_bps","1.5"),"staff"));
        assertThrows(ServiceException.class,()->admin.updateReferralRate(3,map("version",0,"referral_bps",250,"drive_cents",0),"staff"));
        admin.updateReferralRate(3,map("version",0,"referral_bps",250),"staff");
        assertEquals(250,number(admin.list("trips").get(0),"referral_bps"));
        assertEquals(250,number(admin.activityTrips(1).get(0),"referral_bps"));
        assertFalse(((Map<?,?>)business.trips(1L).get(0).get("rules")).containsKey(TripRules.NEW_BOOKING_REFERRAL_BPS));
        assertEquals("original-rules",db.store.required("select rules_snapshot from fy_trip_booking where id=11").get("rules_snapshot"));
        assertThrows(ServiceException.class,()->admin.updateReferralRate(3,map("version",0,"referral_bps",50),"staff"));
        db.store.update("update fy_trip set deadline=?",now().minusMinutes(1));
        assertThrows(ServiceException.class,()->admin.updateReferralRate(3,map("version",1,"referral_bps",0),"staff"));
        assertEquals(1,db.store.count("select count(*) from fy_operations_audit where action='ADJUST_TRIP_REFERRAL'"));
    }
    @Test void bookedTripCanExpandWithoutChangingOrderOrCommercialRules(){
        String rules=text(trip(),"rules_json");service.update(3,body(20,30),"staff");
        assertEquals(30,number(trip(),"capacity"));assertEquals(20,number(trip(),"min_people"));assertEquals(rules,text(trip(),"rules_json"));
        Map<String,Object> order=db.store.required("select * from fy_trip_booking where id=11");assertEquals("original-rules",order.get("rules_snapshot"));assertEquals("original-contract",order.get("contract_snapshot"));assertEquals(138000,number(order,"total_cents"));
        assertEquals(1,db.store.count("select count(*) from fy_operations_audit where action='ADJUST_TRIP_ENROLLMENT'"));
    }
    @Test void formedAtTwentyCanContinueUpToThirty(){
        db.jdbc.update("update fy_trip_booking set people=20");business.form(3,null,null,false);
        assertFalse(flag(business.trips(1L).get(0),"can_book"));
        Map<String,Object> input=body(20,30);input.put("version",number(trip(),"version"));service.update(3,input,"staff");
        Map<String,Object> publicTrip=business.trips(1L).get(0);assertEquals("FORMED",publicTrip.get("status"));assertTrue(flag(publicTrip,"can_book"));assertEquals(10,number(publicTrip,"drive_remaining"));
        TripRules.requireCapacity(trip(),"DRIVE",1,20,20);
        assertThrows(ServiceException.class,()->TripRules.requireCapacity(trip(),"DRIVE",11,20,20));
    }
    @Test void loweringMinimumFormsImmediatelyAndRaisingNeverUnforms(){
        service.update(3,body(8,20),"staff");assertEquals("FORMED",trip().get("status"));
        Map<String,Object> next=body(18,30);next.put("version",number(trip(),"version"));service.update(3,next,"staff");assertEquals("FORMED",trip().get("status"));
        assertEquals(1,db.store.count("select count(*) from fy_operations_audit where action='FORM_TRIP'"));
    }
    @Test void unpaidReservationsCountAndCancelledOnesDoNot(){
        db.jdbc.update("insert into fy_trip_booking values(12,3,102,5,'RIDE','UNPAID','',0,''),(13,3,103,50,'DRIVE','CANCELLED','',0,'')");
        assertEquals(15,number(service.preview(3),"reserved_people"));assertEquals(10,number(service.preview(3),"paid_people"));
        assertThrows(ServiceException.class,()->service.update(3,body(10,14),"staff"));assertEquals(20,number(trip(),"capacity"));
        service.update(3,body(16,25),"staff");assertEquals("OPEN",trip().get("status"));
    }
    @Test void splitQuotasProtectEachModeAndPreserveOtherRules(){
        db.jdbc.update("update fy_trip set rules_json=?",json(map("quota_mode","SPLIT","drive_capacity",10,"ride_capacity",10,"refund_fee_bps",4000,"version",4)));
        Map<String,Object> input=map("version",0,"min_people",20,"drive_capacity",9,"ride_capacity",21,"reason","扩充名额");
        assertThrows(ServiceException.class,()->service.update(3,input,"staff"));input.put("drive_capacity",15);input.put("ride_capacity",15);service.update(3,input,"staff");
        assertEquals(30,number(trip(),"capacity"));assertEquals(15,TripRules.modeCapacity(trip(),"DRIVE"));assertEquals(4000,number(TripRules.read(trip()),"refund_fee_bps"));
    }
    @Test void staleInvalidAndCommercialFieldChangesCannotOverwrite(){
        for(Map<String,Object> input:Arrays.asList(body(31,30),body(20,10001),body(0,30))){assertThrows(ServiceException.class,()->service.update(3,input,"staff"));}
        Map<String,Object> input=body(20,30);input.put("version",1);assertThrows(ServiceException.class,()->service.update(3,input,"staff"));input.put("version",0);input.put("drive_cents",1);assertThrows(ServiceException.class,()->service.update(3,input,"staff"));input.remove("drive_cents");input.put("min_people",1.5);assertThrows(ServiceException.class,()->service.update(3,input,"staff"));
        assertEquals(0,number(trip(),"version"));assertEquals(0,db.store.count("select count(*) from fy_operations_audit"));
    }
    @Test void closedOrExpiredTripsCannotBeReopened(){
        for(String status:Arrays.asList("COMPLETED","FAILED","CANCELLED")){db.jdbc.update("update fy_trip set status=?",status);assertFalse(flag(service.preview(3),"can_edit"));assertThrows(ServiceException.class,()->service.update(3,body(20,30),"staff"));}
        db.jdbc.update("update fy_trip set status='OPEN',deadline=?",now().minusSeconds(1));assertThrows(ServiceException.class,()->service.update(3,body(5,30),"staff"));assertEquals("OPEN",trip().get("status"));
    }
    @Test void auditFailureRollsBackQuotaChange(){
        OperationsService failed=mock(OperationsService.class);doThrow(new IllegalStateException()).when(failed).audit(anyString(),anyString(),anyLong(),anyString());AdminTripEnrollment failing=db.transactional(new AdminTripEnrollment(db.store,failed));
        assertThrows(IllegalStateException.class,()->failing.update(3,body(5,30),"staff"));assertEquals(20,number(trip(),"capacity"));assertEquals("OPEN",trip().get("status"));
    }
    @Test void simultaneousEditorsCannotSilentlyOverwrite()throws Exception{
        ExecutorService workers=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
        try{Callable<Boolean> edit=()->{start.await();try{service.update(3,body(20,30),"staff");return true;}catch(ServiceException stale){return false;}};
            Future<Boolean> a=workers.submit(edit),b=workers.submit(edit);start.countDown();assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));assertEquals(1,number(trip(),"version"));
        }finally{workers.shutdownNow();}
    }
}
