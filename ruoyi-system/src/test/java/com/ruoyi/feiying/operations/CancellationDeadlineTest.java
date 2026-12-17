package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;

class CancellationDeadlineTest {
    RegressionDatabase db;OperationsExpansion service;OperationsService core;
    @BeforeEach void setup(){db=new RegressionDatabase();db.schema(
        "create table fy_trip(id bigint primary key,leader_id bigint,status varchar(20),start_at timestamp,rules_json varchar(4000))",
        "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,status varchar(20),total_cents bigint,refund_fee_cents bigint,active_key varchar(100),version int default 0,rules_snapshot varchar(4000))",
        "create table fy_trip_cancel_request(id bigint auto_increment primary key,booking_id bigint unique,member_id bigint,reason varchar(500),create_time timestamp default current_timestamp)",
        "create table fy_trip_refund_request(id bigint auto_increment primary key,booking_id bigint unique,member_id bigint,amount_cents bigint,fee_cents bigint,reason varchar(500),due_at timestamp,status varchar(20) default 'PENDING',review_reason varchar(500),reviewed_at timestamp,create_time timestamp default current_timestamp)",
        "create table fy_business_payment(id bigint primary key,kind varchar(20),business_id bigint,status varchar(20))",
        "create table fy_business_refund(id bigint auto_increment primary key,refund_no varchar(50),payment_id bigint unique,amount_cents bigint,reason varchar(100),status varchar(20) default 'PENDING')");
        core=mock(OperationsService.class);service=db.transactional(new OperationsExpansion(db.store,core));
        db.store.update("insert into fy_trip values(1,9,'FORMED',?,null)",now().plusHours(36));db.jdbc.update("insert into fy_business_payment values(1,'BOOKING',1,'PAID')");
    }
    void booking(boolean separate,long cancelHours,long refundHours){db.store.update("insert into fy_trip_booking(id,trip_id,member_id,status,total_cents,active_key,rules_snapshot) values(1,1,2,'PAID',10000,'active',?)",json(map("cancel_separate",separate,"cancel_enabled",true,"cancel_before_hours",cancelHours,"refund_enabled",true,"refund_before_hours",refundHours,"refund_fee_bps",1000,"refund_sla_hours",24)));}
    Map<String,Object> consent(){return map("agreed",true,"reason","个人行程调整");}
    @Test void cancellationAndRefundAreDistinctIdempotentActionsAndApprovalDoesNotFakePaymentSuccess(){
        booking(true,24,12);assertThrows(ServiceException.class,()->service.requestRefund(2,1,consent()));
        service.cancelParticipation(2,1,consent());service.cancelParticipation(2,1,consent());
        Map<String,Object> row=db.store.required("select * from fy_trip_booking where id=1");assertEquals("CANCELLED",text(row,"status"));assertEquals(10000,number(row,"total_cents"));assertNull(row.get("active_key"));
        assertEquals(1,db.store.count("select count(*) from fy_trip_cancel_request"));assertEquals(0,db.store.count("select count(*) from fy_business_refund"));
        Map<String,Object> refund=service.requestRefund(2,1,consent());service.requestRefund(2,1,consent());assertEquals(9000,number(refund,"amount_cents"));assertEquals(1000,number(refund,"fee_cents"));
        service.auditRefund(number(refund,"id"),true,"已核对","admin");assertEquals("REFUNDING",text(db.store.required("select status from fy_trip_booking where id=1"),"status"));
        assertEquals("PENDING",text(db.store.required("select status from fy_business_refund"),"status"));assertThrows(ServiceException.class,()->service.auditRefund(number(refund,"id"),true,"重复","admin"));
    }
    @Test void cancellationDeadlineCanExpireWhileRefundDeadlineIsStillOpen(){
        booking(true,48,12);assertThrows(ServiceException.class,()->service.cancelParticipation(2,1,consent()));assertEquals(0,db.store.count("select count(*) from fy_trip_cancel_request"));
        db.jdbc.update("insert into fy_trip_cancel_request(booking_id,member_id,reason) values(1,2,'此前已取消')");db.jdbc.update("update fy_trip_booking set status='CANCELLED'");
        assertEquals(9000,number(service.requestRefund(2,1,consent()),"amount_cents"));
    }
    @Test void refundDeadlineIsCheckedIndependentlyFromCancellation(){booking(true,12,48);service.cancelParticipation(2,1,consent());assertThrows(ServiceException.class,()->service.requestRefund(2,1,consent()));assertEquals(0,db.store.count("select count(*) from fy_trip_refund_request"));}
    @Test void oldOrdersRetainCombinedFlowAndOtherMembersCannotChangeOrders(){booking(false,24,12);assertThrows(ServiceException.class,()->service.cancelParticipation(2,1,consent()));assertThrows(ServiceException.class,()->service.requestRefund(3,1,consent()));assertNotNull(service.requestRefund(2,1,consent()));}
    @Test void failedNotificationRollsBackCancellationAndQuotaRelease(){booking(true,24,12);doThrow(new IllegalStateException("test")).when(core).notice(anyLong(),anyString(),anyString(),anyString(),anyString(),anyString());assertThrows(IllegalStateException.class,()->service.cancelParticipation(2,1,consent()));assertEquals("PAID",text(db.store.required("select status from fy_trip_booking"),"status"));assertEquals(0,db.store.count("select count(*) from fy_trip_cancel_request"));}
    @Test void rejectedRefundCanBeResubmittedButCannotChangeSnapshotFees(){booking(true,24,12);service.cancelParticipation(2,1,consent());long id=number(service.requestRefund(2,1,consent()),"id");service.auditRefund(id,false,"需要补充说明","admin");db.store.update("update fy_trip set rules_json=?",json(map("refund_fee_bps",9000)));Map<String,Object> retried=service.requestRefund(2,1,consent());assertEquals(id,number(retried,"id"));assertEquals(9000,number(retried,"amount_cents"));assertEquals("PENDING",text(retried,"status"));}
    @Test void refundConfigurationCannotLeaveUserWithoutCancellationEntry(){assertThrows(ServiceException.class,()->TripRules.normalize(map("refund_enabled",true,"cancel_enabled",false,"refund_sla_hours",24,"refund_policy","按约定退款")));}

    void calendarBooking(int days){
        booking(true,0,0);
        db.store.update("update fy_trip set start_at=?",now().toLocalDate().plusDays(days).atTime(9,0));
        db.store.update("update fy_trip_booking set rules_snapshot=?",json(map("cancel_separate",true,"cancel_enabled",true,"refund_enabled",true,"refund_fee_mode","CALENDAR_DAYS_V1","refund_sla_hours",24)));
    }
    @Test void calendarFeeLocksAtCancellationAndSurvivesLaterApplication(){
        calendarBooking(2);Map<String,Object> body=consent();body.put("expected_fee_cents",4000);
        service.cancelParticipation(2,1,body);
        // Simulate a later application; cancellation timestamp remains the pricing evidence.
        db.store.update("update fy_trip_cancel_request set create_time=?",now().toLocalDate().minusDays(5).atTime(23,59));
        assertEquals(10000,number(service.requestRefund(2,1,consent()),"amount_cents"));
    }
    @Test void calendarRejectsStaleQuoteBeforeReleasingSeat(){
        calendarBooking(1);Map<String,Object> body=consent();body.put("expected_fee_cents",4000);
        assertThrows(ServiceException.class,()->service.cancelParticipation(2,1,body));
        assertEquals("PAID",text(db.store.required("select status from fy_trip_booking where id=1"),"status"));
        assertEquals(0,db.store.count("select count(*) from fy_trip_cancel_request"));
    }
    @Test void calendarSameDayCanCancelButCannotCreateZeroRefund(){
        calendarBooking(0);Map<String,Object> body=consent();body.put("expected_fee_cents",10000);
        service.cancelParticipation(2,1,body);assertThrows(ServiceException.class,()->service.requestRefund(2,1,consent()));
        assertEquals(0,db.store.count("select count(*) from fy_trip_refund_request"));
    }
    @Test void refundAfterDepartureUsesEarlierCancellationRatherThanRequestDay(){
        calendarBooking(-2);
        db.store.update("update fy_trip_booking set status='CANCELLED'");
        db.store.update("insert into fy_trip_cancel_request(booking_id,member_id,reason,create_time) values(1,2,'按原约定取消',?)",now().toLocalDate().minusDays(4).atTime(23,59));
        assertEquals(6000,number(service.requestRefund(2,1,consent()),"amount_cents"));
    }

    private void calendarApprovalFlow(int days,long expectedFee){
        calendarBooking(days);Map<String,Object> body=consent();body.put("expected_fee_cents",expectedFee);
        service.cancelParticipation(2,1,body);service.cancelParticipation(2,1,body);
        assertEquals(1,db.store.count("select count(*) from fy_trip_cancel_request"));
        Map<String,Object> request=service.requestRefund(2,1,consent());
        assertEquals(expectedFee,number(request,"fee_cents"));assertEquals(10000-expectedFee,number(request,"amount_cents"));
        long requestId=number(request,"id");
        service.auditRefund(requestId,false,"补充退款原因","admin");
        db.store.update("update fy_trip set rules_json=?",json(map("refund_fee_mode","FIXED","refund_fee_bps",9900)));
        request=service.requestRefund(2,1,consent());assertEquals(requestId,number(request,"id"));
        assertEquals(10000-expectedFee,number(request,"amount_cents"));
        service.auditRefund(requestId,true,"已核对","admin");
        Map<String,Object> task=db.store.required("select * from fy_business_refund");
        assertEquals(10000-expectedFee,number(task,"amount_cents"));assertEquals("PENDING",text(task,"status"));
        assertEquals("REFUNDING",text(db.store.required("select status from fy_trip_booking where id=1"),"status"));
        assertThrows(ServiceException.class,()->service.auditRefund(requestId,true,"重复审核","admin"));
        assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
    }
    @Test void calendarThreeDaysThroughCancellationRejectionResubmissionAndApproval(){calendarApprovalFlow(3,0);}
    @Test void calendarTwoDaysThroughCancellationRejectionResubmissionAndApproval(){calendarApprovalFlow(2,4000);}
    @Test void calendarOneDayThroughCancellationRejectionResubmissionAndApproval(){calendarApprovalFlow(1,6000);}
}
