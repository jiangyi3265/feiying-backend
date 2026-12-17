package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class MemberOverviewTest {
    RegressionDatabase db; MemberBookings bookings; OperationsService service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_member(member_id bigint primary key,status varchar(1),del_flag varchar(1))",
            "create table fy_signup(signup_id bigint primary key,member_id bigint,signup_no varchar(30),activity_name varchar(50),people_num int,amount decimal(18,2),signup_status varchar(20),create_time timestamp default current_timestamp,del_flag varchar(1) default '0',activity_id bigint default 1,vehicle_id bigint,contact_name varchar(50),phone varchar(20))",
            "create table fy_activity(activity_id bigint primary key,title varchar(50),image varchar(100),date_text varchar(100))",
            "create table fy_trip(id bigint primary key,activity_id bigint,start_at timestamp,end_at timestamp,status varchar(20))",
            "create table fy_trip_completion(trip_id bigint primary key,status varchar(24),create_time timestamp)",
            "create table fy_trip_booking(id bigint primary key,member_id bigint,trip_id bigint,booking_no varchar(30),people int,total_cents bigint,status varchar(20),create_time timestamp default current_timestamp,vehicle_id bigint,contact_name varchar(50),phone varchar(20),mode varchar(10))",
            "create table fy_trip_review(id bigint primary key,booking_id bigint unique,visible boolean,deleted boolean)",
            "create table fy_shop_order(member_id bigint,total_cents bigint,order_status varchar(20))",
            "create table fy_member_plan(id bigint primary key,name varchar(50),enabled boolean,rank_no int,consumption_cents bigint)",
            "create table fy_member_purchase(plan_id bigint,member_id bigint,status varchar(20),lifetime boolean,expires_at timestamp)");
        db.jdbc.update("insert into fy_member values(1,'0','0'),(2,'0','0'),(3,'1','0')");
        db.jdbc.update("insert into fy_activity(activity_id,title,image,date_text) values(1,'测试行程','/static/images/desert-car.jpg','10月18日')");db.jdbc.update("insert into fy_trip(id,activity_id,status) values(1,1,'FORMED')");
        bookings=new MemberBookings(db.store);service=new OperationsService(db.store,mock(MemberIdentityService.class));
    }
    @Test void oldAndNewIdsMayOverlapWithoutDroppingEitherAndStatusesAgreeWithMetrics(){
        db.jdbc.update("insert into fy_signup(signup_id,member_id,signup_no,activity_name,people_num,amount,signup_status) values(1,1,'OLD1','旧报名',1,12.34,'进行中'),(2,2,'OTHER','他人报名',1,1,'进行中')");
        String[] states={"UNPAID","PAID","COMPLETED","REFUNDING","REFUNDED","CANCELLED"};
        for(int i=0;i<states.length;i++)db.store.update("insert into fy_trip_booking(id,member_id,trip_id,booking_no,people,total_cents,status) values(?,1,1,?,2,12345,?)",i+1,"NEW"+i,states[i]);
        assertEquals(7,bookings.list(1,"全部").size());assertEquals(2,bookings.list(1,"进行中").size());assertEquals(1,bookings.list(1,"已退款").size());
        assertEquals(4,number(bookings.metrics(1).get(0),"value"));assertEquals(2,number(bookings.metrics(1).get(1),"value"));
        assertEquals(0,new BigDecimal("123.45").compareTo((BigDecimal)bookings.list(1,"待付款").get(0).get("amount")));
        assertEquals("TRIP",text(bookings.list(1,"待付款").get(0),"source"));
        assertEquals(1,number(bookings.list(1,"待付款").get(0),"activity_id"));
        assertEquals("/static/images/desert-car.jpg",text(bookings.list(1,"待付款").get(0),"image"));
        assertEquals("FORMED",text(bookings.list(1,"待付款").get(0),"trip_status"));
        assertThrows(ServiceException.class,()->bookings.list(1,"ALL' OR 1=1"));assertThrows(ServiceException.class,()->bookings.list(3,"全部"));
    }
    @Test void highestEffectiveLevelUsesCompletedConsumptionAndValidPurchasesOnly(){
        db.jdbc.update("insert into fy_member_plan values(1,'消费会员',true,1,10000),(2,'年卡',true,2,0),(3,'终身卡',true,3,0),(4,'已停用等级',false,4,1)");
        assertEquals("普通会员",service.memberLevel(1));
        db.jdbc.update("insert into fy_shop_order values(1,12000,'COMPLETED'),(2,999999,'COMPLETED')");assertEquals("消费会员",service.memberLevel(1));
        db.store.update("insert into fy_member_purchase values(2,1,'PAID',false,?)",now().minusDays(1));assertEquals("消费会员",service.memberLevel(1));
        db.store.update("update fy_member_purchase set expires_at=?",now().plusDays(2));assertEquals("年卡",service.memberLevel(1));
        db.jdbc.update("insert into fy_member_purchase values(3,1,'PAID',true,null)");assertEquals("终身卡",service.memberLevel(1));
        db.jdbc.update("update fy_member_purchase set status='REFUNDED' where plan_id=3");assertEquals("年卡",service.memberLevel(1));
    }
    @Test void mergesChronologicalOrderAndUsesSourceToBreakOverlappingIdTies(){
        db.jdbc.update("insert into fy_signup(signup_id,member_id,signup_no,activity_name,people_num,amount,signup_status,create_time) values(1,1,'OLD1','旧报名',1,10,'进行中','2026-09-20 10:00:00'),(2,1,'OLD2','旧报名',1,10,'已完成','2026-09-22 10:00:00')");
        db.jdbc.update("insert into fy_trip_booking(id,member_id,trip_id,booking_no,people,total_cents,status,create_time) values(1,1,1,'NEW1',1,1000,'PAID','2026-09-20 10:00:00'),(2,1,1,'NEW2',1,1000,'COMPLETED','2026-09-21 10:00:00')");
        java.util.List<java.util.Map<String,Object>> rows=bookings.list(1,"全部");
        assertEquals(java.util.Arrays.asList("OLD2","NEW2","OLD1","NEW1"),rows.stream().map(row->text(row,"booking_no")).collect(java.util.stream.Collectors.toList()));
        assertEquals(4,number(bookings.metrics(1).get(0),"value"));
        assertEquals(2,number(bookings.metrics(1).get(1),"value"));
        assertEquals(2,number(bookings.metrics(1).get(2),"value"));
    }
    @Test void excludesDeletedLegacyRowsAndCancelledBookingsFromActiveCount(){
        db.jdbc.update("insert into fy_signup(signup_id,member_id,signup_no,activity_name,people_num,amount,signup_status,del_flag) values(1,1,'OLD1','已删除',1,10,'进行中','2'),(2,1,'OLD2','退款',1,10,'已退款','0')");
        db.jdbc.update("insert into fy_trip_booking(id,member_id,trip_id,booking_no,people,total_cents,status) values(1,1,1,'NEW1',1,1000,'CANCELLED')");
        assertEquals(2,bookings.list(1,"全部").size());
        assertEquals(1,bookings.list(1,"已退款").size());
        assertEquals(0,number(bookings.metrics(1).get(0),"value"));
        assertTrue(bookings.list(2,"全部").isEmpty());
        assertEquals(0,number(bookings.metrics(2).get(0),"value"));
    }
    @Test void pendingReviewsAreOwnedCompletedAndNotPreviouslyReviewedEvenWhenTextWasHidden(){
        db.jdbc.update("insert into fy_trip_booking(id,member_id,trip_id,booking_no,people,total_cents,status) values(1,1,1,'PENDING',2,1000,'COMPLETED'),(2,1,1,'DONE',1,1000,'COMPLETED'),(3,2,1,'OTHER',1,1000,'COMPLETED'),(4,1,1,'CANCEL',1,1000,'CANCELLED'),(5,1,1,'REFUND',1,1000,'REFUNDED'),(6,1,1,'PAID',1,1000,'PAID')");
        db.jdbc.update("insert into fy_trip_review values(1,2,false,true)");
        db.jdbc.update("insert into fy_signup(signup_id,member_id,signup_no,activity_name,people_num,amount,signup_status) values(1,1,'OLD','旧报名',1,10,'已完成')");
        assertEquals(1,bookings.list(1,"待评价").size());
        assertEquals("PENDING",text(bookings.list(1,"待评价").get(0),"booking_no"));
        assertEquals(3,bookings.list(1,"已完成").size());
        db.jdbc.update("insert into fy_trip_review values(2,1,true,false)");
        assertTrue(bookings.list(1,"待评价").isEmpty());
        assertEquals(1,number(bookings.list(1,"已完成").stream().filter(r->text(r,"booking_no").equals("PENDING")).findFirst().get(),"reviewed"));
    }
}
