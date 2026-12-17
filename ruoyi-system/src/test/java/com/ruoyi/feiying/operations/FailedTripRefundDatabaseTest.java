package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.now;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import com.ruoyi.feiying.service.MemberIdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Real SQL/transactions; no external payment requests or customer notifications. */
class FailedTripRefundDatabaseTest {
    RegressionDatabase db;
    OperationsService service;
    @BeforeEach void setup() {
        db=new RegressionDatabase();
        db.schema(
            "create table fy_trip(id bigint primary key,leader_id bigint,status varchar(24),min_people int,capacity int,manual_allowed boolean,formed_at timestamp,formed_by varchar(100),version int default 0,deadline timestamp)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,people int,status varchar(24),active_key varchar(100),coupon_id bigint)",
            "create table fy_business_payment(id bigint primary key,kind varchar(24),business_id bigint,member_id bigint,amount_cents bigint)",
            "create table fy_business_refund(id bigint auto_increment primary key,refund_no varchar(100) unique,payment_id bigint unique,amount_cents bigint,reason varchar(200),status varchar(24) default 'PENDING',channel_id varchar(100),error_message varchar(200),update_time timestamp)",
            "create table fy_trip_refund_request(booking_id bigint,status varchar(24),review_reason varchar(200),reviewed_at timestamp)",
            "create table fy_operations_audit(actor varchar(50),action varchar(60),business_id bigint,detail varchar(500))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(300),page varchar(200))"
        );
        db.jdbc.update("insert into fy_trip(id,leader_id,status,min_people,capacity,deadline) values(1,100,'OPEN',15,25,?),(2,100,'OPEN',15,25,?)",now().minusMinutes(1),now().plusDays(7));
        db.jdbc.update("insert into fy_trip_booking(id,trip_id,member_id,people,status,active_key) values(11,1,101,2,'PAID','101:1'),(12,1,102,1,'UNPAID','102:1'),(13,2,103,2,'PAID','103:2')");
        db.jdbc.update("insert into fy_business_payment values(21,'BOOKING',11,101,226000),(23,'BOOKING',13,103,226000)");
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
    }
    String status(String table,long id){return db.jdbc.queryForObject("select status from "+table+" where id=?",String.class,id);}

    @Test void cutoffQueuesFullPaidAmountOnceAndDoesNotMoveCustomersToNextPeriod() {
        db.jdbc.update("insert into fy_trip_refund_request values(11,'PENDING',null,null)");
        service.failTrip(1);service.failTrip(1);
        assertEquals("FAILED",status("fy_trip",1));
        assertEquals("REFUNDING",status("fy_trip_booking",11));
        assertEquals("UNPAID",status("fy_trip_booking",12));
        assertEquals("OPEN",status("fy_trip",2));
        assertEquals("PAID",status("fy_trip_booking",13));
        assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
        assertEquals(226000,db.store.count("select amount_cents from fy_business_refund"));
        assertEquals("SUPERSEDED",db.jdbc.queryForObject("select status from fy_trip_refund_request",String.class));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice where body='截止时间未成团'"));
        assertEquals(1,db.store.count("select count(*) from fy_operations_audit where action='TRIP_FAILED'"));
    }
    @Test void channelConfirmationIsRequiredAndDuplicateCallbackIsHarmless() {
        service.failTrip(1);
        String no=db.jdbc.queryForObject("select refund_no from fy_business_refund",String.class);
        assertThrows(RuntimeException.class,()->service.refunded(no,"channel",1));
        assertEquals("REFUNDING",status("fy_trip_booking",11));
        assertEquals("PENDING",status("fy_business_refund",1));
        service.refunded(no,"channel",226000);service.refunded(no,"channel",226000);
        assertEquals("REFUNDED",status("fy_trip_booking",11));
        assertEquals("SUCCESS",status("fy_business_refund",1));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice where event_key='refunded:1'"));
    }
    @Test void beforeCutoffDoesNotFailEvenWhenBelowMinimum() {
        db.jdbc.update("update fy_trip set deadline=? where id=1",now().plusHours(1));
        service.failTrip(1);
        assertEquals("OPEN",status("fy_trip",1));
        assertEquals(0,db.store.count("select count(*) from fy_business_refund"));
    }
    @Test void enoughPaidParticipantsFormInsteadOfRefunding() {
        db.jdbc.update("update fy_trip_booking set people=15 where id=11");
        service.failTrip(1);
        assertEquals("FORMED",status("fy_trip",1));
        assertEquals(0,db.store.count("select count(*) from fy_business_refund"));
    }
    @Test void missingPaymentRollsBackFailureAndPreservesPaidBooking() {
        db.jdbc.update("delete from fy_business_payment where id=21");
        assertThrows(RuntimeException.class,()->service.failTrip(1));
        assertEquals("OPEN",status("fy_trip",1));
        assertEquals("PAID",status("fy_trip_booking",11));
        assertEquals(0,db.store.count("select count(*) from fy_member_notice"));
    }
}
