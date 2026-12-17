package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.service.MemberIdentityService;

class TripCompletionEvidenceTest {
    RegressionDatabase db;
    OperationsService target, service;
    OperationsExpansion workflow;
    @BeforeEach void setup() {
        db=new RegressionDatabase();
        db.schema(
            "create table fy_trip(id bigint primary key,status varchar(24),version int,end_at timestamp,rules_json varchar(1000),start_at timestamp,leader_id bigint,activity_id bigint,settlement_bps int)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,status varchar(24),total_cents bigint,refund_fee_cents bigint)",
            "create table fy_trip_completion(id bigint auto_increment primary key,trip_id bigint unique,leader_id bigint,location_name varchar(200),latitude decimal(10,7),longitude decimal(10,7),photos_json text,note varchar(1000),status varchar(24) default 'PENDING',reason varchar(500),create_time timestamp not null,reviewed_at timestamp)",
            "create table fy_private_file(id varchar(80),member_id bigint,media_type varchar(50))",
            "create table fy_leader(member_id bigint,name varchar(50),status varchar(24))",
            "create table fy_activity(activity_id bigint,title varchar(100))",
            "create table fy_member(member_id bigint,nick_name varchar(50),real_name varchar(50),phone varchar(20),withdrawable decimal(12,2),earnings decimal(12,2),status char(1),del_flag char(1))",
            "create table fy_trip_settlement(trip_id bigint primary key,member_id bigint,gross_cents bigint,platform_cents bigint,advance_cents bigint,net_cents bigint)",
            "create table fy_business_payout(trip_id bigint,kind varchar(24),status varchar(24),amount_cents bigint)",
            "create table fy_wallet_ledger(event_key varchar(120) primary key,member_id bigint,delta_cents bigint,kind varchar(24),business_id bigint)",
            "create table fy_trip_refund_request(booking_id bigint,status varchar(24))",
            "create table fy_member_notice(event_key varchar(120) primary key,member_id bigint,kind varchar(24),title varchar(100),body varchar(500),page varchar(100))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_trip values(1,'FORMED',0,?,'{}',?,700,42,1000)",now().minusDays(1),now().minusDays(2));
        db.store.update("insert into fy_trip_booking values(10,1,100,'PAID',10000,0),(11,1,101,'REFUNDED',10000,0),(12,1,102,'CANCELLED',10000,0)");
        db.store.update("insert into fy_member(member_id,status,del_flag) values(700,'0','0'),(701,'0','0')");
        db.store.update("insert into fy_leader values(700,'A','APPROVED'),(701,'B','APPROVED')");
        db.store.update("insert into fy_activity values(42,'test')");
        db.store.update("insert into fy_private_file values('photo',700,'image/jpeg')");
        target=spy(new OperationsService(db.store,mock(MemberIdentityService.class)));
        service=db.transactional(target);
        workflow=db.transactional(new OperationsExpansion(db.store,service));
    }
    private LocalDateTime underway(){
        LocalDateTime planned=now().plusHours(5).withNano(0);
        db.store.update("update fy_trip set start_at=?,end_at=?,rules_json=? where id=1",now().minusHours(3),planned,json(map("version",4)));
        return planned;
    }
    private Map<String,Object> evidence(){
        return map("location_name","结束点","latitude",38.91,"longitude",111.88,"note","安全到达",
            "photos",Collections.singletonList(map("id","photo")),"create_time","2099-12-31 23:59:59");
    }
    private Map<String,Object> submission(){return db.store.required("select * from fy_trip_completion where trip_id=1");}
    @Test void earlySubmissionUsesServerTimeAndApprovalStillRequiresSeparateSettlement(){
        LocalDateTime planned=underway(),before=now().withNano(0);
        assertThrows(ServiceException.class,()->service.completeTrip(1,null,"admin"));
        workflow.completion(700,1,evidence());
        LocalDateTime submitted=date(submission().get("create_time"));
        assertFalse(submitted.isBefore(before)||submitted.isAfter(now()));
        assertEquals("PENDING",submission().get("status"));
        assertThrows(ServiceException.class,()->workflow.completion(700,1,evidence()));
        assertThrows(ServiceException.class,()->service.completeTrip(1,700L,"leader"));
        assertThrows(ServiceException.class,()->service.settle(1,"admin"));
        OperationsAdmin admin=new OperationsAdmin(db.store,service);
        assertEquals(planned,admin.list("trips").get(0).get("end_at"));
        // Simulate a later review without depending on a sleep or the machine time zone.
        LocalDateTime actual=submitted.minusMinutes(30);
        db.store.update("update fy_trip_completion set create_time=?",actual);
        workflow.auditCompletion(1,true,"","admin");
        assertEquals("APPROVED",submission().get("status"));
        Map<String,Object> completed=admin.list("trips").get(0);
        assertEquals("COMPLETED",completed.get("status"));
        assertEquals(actual,completed.get("end_at"));
        assertEquals(actual,completed.get("actual_end_at"));
        assertEquals(planned,completed.get("planned_end_at"));
        assertEquals(planned,db.store.required("select end_at from fy_trip where id=1").get("end_at"));
        assertEquals(0,db.store.count("select count(*) from fy_wallet_ledger"));
        assertThrows(ServiceException.class,()->workflow.auditCompletion(1,true,"","admin"));
        assertEquals(9000,number(service.settle(1,"finance"),"net_cents"));
        service.settle(1,"finance");
        assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger where member_id=700 and delta_cents=9000"));
    }
    @Test void rejectionResubmissionAndRefundHoldPreserveReviewBoundary(){
        underway();
        workflow.completion(700,1,evidence());
        workflow.auditCompletion(1,false,"请补照片","admin");
        assertThrows(ServiceException.class,()->service.completeTrip(1,null,"admin"));
        db.store.update("update fy_trip_completion set create_time=?",now().minusHours(1));
        LocalDateTime before=now().withNano(0);
        workflow.completion(700,1,evidence());
        assertFalse(date(submission().get("create_time")).isBefore(before));
        assertNull(submission().get("reviewed_at"));
        assertNull(submission().get("reason"));
        db.store.update("insert into fy_trip_refund_request values(10,'PENDING')");
        assertThrows(ServiceException.class,()->workflow.auditCompletion(1,true,"","admin"));
        assertEquals("PENDING",submission().get("status"));
        assertNull(submission().get("reviewed_at"));
        assertEquals(0,db.store.count("select count(*) from fy_trip_completed_booking"));
        db.store.update("update fy_trip_refund_request set status='REJECTED'");
        workflow.auditCompletion(1,true,"","admin");
        assertEquals(1,db.store.count("select count(*) from fy_trip_completed_booking"));
    }
    @Test void disallowBeforeDepartureWrongLeaderInvalidEvidenceAndUnformedTrips(){
        underway();
        assertThrows(ServiceException.class,()->workflow.completion(701,1,evidence()));
        Map<String,Object> form=evidence();form.remove("longitude");
        assertThrows(ServiceException.class,()->workflow.completion(700,1,form));
        Map<String,Object> empty=evidence();empty.put("photos",Collections.emptyList());
        assertThrows(ServiceException.class,()->workflow.completion(700,1,empty));
        db.store.update("update fy_trip set status='OPEN'");
        assertThrows(ServiceException.class,()->workflow.completion(700,1,evidence()));
        db.store.update("update fy_trip set status='FORMED',start_at=?",now().plusHours(1));
        assertThrows(ServiceException.class,()->workflow.completion(700,1,evidence()));
        assertEquals(0,db.store.count("select count(*) from fy_trip_completion"));
    }
    @Test void legacyTripsCannotBypassReviewBeforePlannedEnd(){
        assertThrows(ServiceException.class,()->service.completeTrip(1,null,"admin"));
        db.store.update("update fy_trip set end_at=?",now().plusHours(1));
        assertThrows(ServiceException.class,()->service.completeTrip(1,null,"admin"));
        workflow.completion(700,1,evidence());
        assertThrows(ServiceException.class,()->service.completeTrip(1,null,"admin"));
        workflow.auditCompletion(1,true,"","admin");
        assertEquals("APPROVED",submission().get("status"));
    }
    @Test void defaultReferralRewardsOnlyCompletedPaidBookingsOnce(){
        underway();
        Map<String,Object> rules=TripRules.normalize(map());
        assertEquals(100,number(rules,"referral_bps"));
        assertEquals(0,number(TripRules.normalize(map("referral_bps",0)),"referral_bps"));
        db.schema("alter table fy_trip_booking add referrer_id bigint",
            "create table fy_reward_task(event_key varchar(100) primary key,member_id bigint,booking_id bigint,kind varchar(24),amount_cents bigint,status varchar(24),due_at timestamp)");
        db.store.update("update fy_trip set rules_json=?",json(rules));
        db.store.update("update fy_trip_booking set referrer_id=701,total_cents=13800");
        workflow.completion(700,1,evidence());
        assertEquals(0,db.store.count("select count(*) from fy_reward_task"));
        workflow.auditCompletion(1,true,"","admin");
        service.completeTrip(1,null,"admin");
        assertEquals(1,db.store.count("select count(*) from fy_reward_task"));
        assertEquals(138,db.store.count("select amount_cents from fy_reward_task where member_id=701 and booking_id=10 and kind='REFERRAL'"));
    }
    @Test void onlyNewOrdersTakeEachRateAndPreviouslyApprovedReferralTermsAreHonored() {
        db.schema("alter table fy_trip add deadline timestamp",
            "alter table fy_trip add drive_cents bigint default 168000","alter table fy_trip add ride_cents bigint default 168000",
            "alter table fy_trip_booking add referrer_id bigint","alter table fy_trip_booking add rules_snapshot varchar(5000)",
            "create table fy_reward_task(event_key varchar(100) primary key,member_id bigint,booking_id bigint,kind varchar(24),amount_cents bigint,status varchar(24),due_at timestamp)");
        db.store.update("update fy_trip set start_at=?,end_at=?,deadline=?,rules_json=?",now().plusDays(2),now().plusDays(3),now().plusDays(1),json(TripRules.normalize(map())));
        // The original order predates the already approved change from zero to one percent.
        db.store.update("update fy_trip_booking set total_cents=168000,referrer_id=701,rules_snapshot=?",json(map("version",4,"referral_bps",0)));
        OperationsAdmin admin=db.transactional(new OperationsAdmin(db.store,service));
        admin.updateReferralRate(1,map("version",0,"referral_bps",250),"staff");
        bookWithCurrentRate(13);
        admin.updateReferralRate(1,map("version",1,"referral_bps",0),"staff");
        bookWithCurrentRate(14);
        db.store.update("update fy_trip set start_at=?,end_at=?,deadline=?",now().minusDays(2),now().plusDays(1),now().minusDays(3));
        workflow.completion(700,1,evidence());
        workflow.auditCompletion(1,true,"","staff");
        service.completeTrip(1,null,"staff");
        assertEquals(1680,db.store.count("select amount_cents from fy_reward_task where booking_id=10"));
        assertEquals(4200,db.store.count("select amount_cents from fy_reward_task where booking_id=13"));
        assertEquals(0,db.store.count("select count(*) from fy_reward_task where booking_id=14"));
        assertEquals(2,db.store.count("select count(*) from fy_reward_task"));
    }
    private void bookWithCurrentRate(long orderId) {
        Map<String,Object> trip=db.store.required("select * from fy_trip where id=1");
        db.store.update("insert into fy_trip_booking(id,trip_id,member_id,status,total_cents,referrer_id,rules_snapshot) values(?,1,?,'PAID',168000,701,?)",
            orderId,1000+orderId,json(TripRules.bookingRules(trip)));
    }
    @Test void completionRecordsOnlyAttendeesAndRepeatIsIdempotent() {
        workflow.completion(700,1,evidence());
        workflow.auditCompletion(1,true,"","test");
        service.completeTrip(1,null,"test");
        assertEquals(1,db.store.count("select count(*) from fy_trip_completed_booking"));
        assertEquals(1,db.store.count("select count(*) from fy_trip_completed_booking where booking_id=10 and trip_id=1 and member_id=100"));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice where kind='REVIEW' and member_id=100"));
        db.store.update("update fy_trip_booking set status='REFUNDED' where id=10");
        assertEquals(1,db.store.count("select count(*) from fy_trip_completed_booking"));
    }
    @Test void failedCompletionRollsBackEvidenceAndBookingTogether() {
        workflow.completion(700,1,evidence());
        doThrow(new IllegalStateException("notification failure")).when(target).notice(anyLong(),anyString(),anyString(),anyString(),anyString(),anyString());
        assertThrows(IllegalStateException.class,()->workflow.auditCompletion(1,true,"","test"));
        assertEquals("PENDING",submission().get("status"));
        assertEquals(0,db.store.count("select count(*) from fy_trip_completed_booking"));
        assertEquals("PAID",text(db.store.required("select status from fy_trip_booking where id=10"),"status"));
        assertEquals("FORMED",text(db.store.required("select status from fy_trip where id=1"),"status"));
    }
}
