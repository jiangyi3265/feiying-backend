package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.service.MemberIdentityService;
import com.ruoyi.common.exception.ServiceException;

class PromotionInsightsTest {
    RegressionDatabase db;PromotionInsights insights;OperationsService service;
    @BeforeEach void setup(){db=new RegressionDatabase();db.schema(
        "create table fy_member(member_id bigint primary key,status varchar(1),del_flag varchar(1),earnings decimal(18,2),withdrawable decimal(18,2),nick_name varchar(50),real_name varchar(50),phone varchar(30))",
        "create table fy_share_event(id bigint auto_increment primary key,member_id bigint,activity_id bigint,request_id varchar(100),create_time timestamp default current_timestamp,unique(member_id,request_id))",
        "create table fy_share_visit(referrer_id bigint,visitor_id bigint,activity_id bigint,create_time timestamp default current_timestamp)",
        "create table fy_invite_visit(referrer_id bigint,visitor_id bigint,store_id bigint default 0,create_time timestamp default current_timestamp,last_visit_at timestamp default current_timestamp,unique(referrer_id,visitor_id,store_id))",
        "create table fy_share_click(share_id bigint,visitor_id bigint,primary key(share_id,visitor_id))",
        "create table fy_trip_booking(id bigint primary key,member_id bigint,referrer_id bigint,trip_id bigint,booking_no varchar(50),status varchar(20),create_time timestamp default current_timestamp)",
        "create table fy_trip(id bigint primary key,activity_id bigint)","create table fy_activity(activity_id bigint primary key,title varchar(50))",
        "create table fy_reward_task(booking_id bigint,member_id bigint,kind varchar(20),amount_cents bigint,status varchar(20))",
        "create table fy_partner_store(id bigint primary key,name varchar(50),city varchar(50),enabled boolean)");
        db.jdbc.update("insert into fy_member(member_id,status,del_flag,earnings,withdrawable) values(1,'0','0',12.34,10),(2,'0','0',0,0),(3,'0','0',0,0),(4,'1','0',0,0)");
        db.jdbc.update("insert into fy_trip values(1,1)");db.jdbc.update("insert into fy_activity values(1,'公开活动')");
        db.jdbc.update("insert into fy_partner_store values(1,'合作门店','银川',true),(2,'关闭门店','银川',false)");
        insights=new PromotionInsights(db.store);service=new OperationsService(db.store,mock(MemberIdentityService.class));
    }
    @Test void visitsDeduplicateAcrossSourcesAndRefundsDoNotCountAsConversions(){
        db.store.update("insert into fy_share_event values(1,1,0,'share-request',?),(2,1,1,'second-request',?)",now(),now());
        db.jdbc.update("insert into fy_share_visit(referrer_id,visitor_id,activity_id) values(1,2,1)");db.jdbc.update("insert into fy_invite_visit(referrer_id,visitor_id) values(1,2),(1,3)");
        db.store.update("insert into fy_trip_booking values(1,2,1,1,'BOOK1','PAID',?),(2,3,1,1,'BOOK2','REFUNDED',?)",now(),now());
        db.jdbc.update("insert into fy_reward_task values(1,1,'REFERRAL',500,'PENDING'),(1,3,'REFERRAL',99999,'SUCCESS')");
        insights.click(1,2,0,"share-request");insights.click(1,2,0,"share-request");insights.click(1,3,0,"fake-request");
        Map<String,Object> result=insights.dashboard(1);assertEquals("50.00",result.get("reachRate").toString());assertEquals("50.00",result.get("conversionRate").toString());
        assertEquals(1,db.store.count("select count(*) from fy_share_click"));assertEquals(2,number(((List<Map<String,Object>>)result.get("metrics")).get(1),"value"));
        List<Map<String,Object>> customers=(List<Map<String,Object>>)result.get("customers");Map<String,Object> paid=customers.stream().filter(c->"BOOK1".equals(c.get("bookingNo"))).findFirst().orElseThrow();
        assertEquals("0.00",paid.get("commission").toString());assertEquals("5.00",paid.get("pendingCommission").toString());assertFalse(paid.containsKey("phone"));
        assertEquals(1,((List<?>)result.get("stores")).size());assertEquals(7,((List<?>)result.get("trendDates")).size());
    }
    @Test void emptyDashboardHasZeroRatesAndDisabledMembersAreRejected(){assertEquals("0",insights.dashboard(2).get("conversionRate").toString());assertTrue(((List<?>)insights.dashboard(2).get("customers")).isEmpty());assertThrows(ServiceException.class,()->insights.dashboard(4));}
    @Test void genericInvitesRequireAnActiveReferrerAndEnabledStoreAndIgnoreSelfVisits(){
        service.trackInvitation(1,map("store_id",1,"request_id","request-1234"));
        service.invitationVisit(1,map("referrer_id",1,"store_id",1,"share_request_id","request-1234"));assertEquals(0,db.store.count("select count(*) from fy_invite_visit"));
        service.invitationVisit(2,map("referrer_id",1,"store_id",1,"share_request_id","request-1234"));service.invitationVisit(2,map("referrer_id",1,"store_id",1,"share_request_id","request-1234"));
        assertEquals(1,db.store.count("select count(*) from fy_invite_visit"));assertEquals(1,db.store.count("select count(*) from fy_share_click"));
        assertThrows(ServiceException.class,()->service.invitationVisit(2,map("referrer_id",4,"store_id",1)));assertThrows(ServiceException.class,()->service.invitationStore(2));
    }
}
