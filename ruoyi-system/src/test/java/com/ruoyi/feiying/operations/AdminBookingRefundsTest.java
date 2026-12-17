package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class AdminBookingRefundsTest {
    RegressionDatabase db; AdminBookingRefunds service; OperationsService business;
    @BeforeEach void setup() {
        db=new RegressionDatabase();business=mock(OperationsService.class);
        db.schema(
            "create table fy_activity(activity_id bigint primary key,title varchar(200))",
            "create table fy_trip(id bigint primary key,activity_id bigint,start_at timestamp,end_at timestamp,status varchar(24))",
            "create table fy_trip_booking(id bigint primary key,booking_no varchar(40),trip_id bigint,member_id bigint,contact_name varchar(50),phone varchar(20),people int,total_cents bigint,status varchar(24),version int,active_key varchar(80),refund_fee_cents bigint,rules_snapshot varchar(500),roster_cipher varchar(500))",
            "create table fy_business_payment(id bigint primary key,member_id bigint,kind varchar(24),business_id bigint unique,amount_cents bigint,status varchar(24),transaction_id varchar(100))",
            "create table fy_business_refund(id bigint auto_increment primary key,refund_no varchar(40) unique,payment_id bigint unique,amount_cents bigint,status varchar(24) default 'PENDING',reason varchar(200),error_message varchar(500),create_time timestamp default current_timestamp,update_time timestamp default current_timestamp)",
            "create table fy_trip_refund_request(id bigint auto_increment primary key,booking_id bigint unique,member_id bigint,amount_cents bigint,fee_cents bigint,reason varchar(500),status varchar(24),review_reason varchar(500),due_at timestamp,reviewed_at timestamp)",
            "create table fy_trip_cancel_request(id bigint auto_increment primary key,booking_id bigint unique,member_id bigint,reason varchar(500))",
            "create table fy_trip_settlement(trip_id bigint primary key)",
            "create table fy_reward_task(id bigint primary key,booking_id bigint)");
        db.jdbc.update("insert into fy_activity values(1,'退款测试活动')");
        db.jdbc.update("insert into fy_trip values(3,1,'2026-11-28 08:00:00','2026-11-28 20:00:00','OPEN')");
        db.jdbc.update("insert into fy_trip_booking values(11,'TB_TEST',3,9,'测试客户','13800000000',1,13800,'PAID',4,'active',0,'{\"refund_enabled\":false,\"cancel_enabled\":false}','never-expose')");
        db.jdbc.update("insert into fy_business_payment values(21,9,'BOOKING',11,13800,'PAID','WX_TRANSACTION')");
        service=db.transactional(new AdminBookingRefunds(db.store,business));
    }
    Map<String,Object> body(){return map("confirmed",true,"reason","客户报错活动","booking_no","TB_TEST","expected_amount_cents",13800L,"expected_version",4L);}
    long count(String table){return db.store.count("select count(*) from "+table);}
    @SuppressWarnings("unchecked") Map<String,Object> refund(Map<String,Object> preview){return (Map<String,Object>)preview.get("refund");}
    void untouched(){assertEquals("PAID",db.store.required("select status from fy_trip_booking where id=11").get("status"));assertEquals(0,count("fy_business_refund"));assertEquals(0,count("fy_trip_cancel_request"));}

    @Test void closedSelfServiceOrderCanReceiveExplicitStaffFullRefundWithoutRewritingRules(){
        assertEquals(true,service.preview(11).get("can_refund"));
        String rules=db.store.required("select rules_snapshot from fy_trip_booking where id=11").get("rules_snapshot").toString();
        Map<String,Object> result=service.refund(11,body(),"staff-test");
        assertEquals("PENDING",refund(result).get("status"));assertEquals(13800,number(refund(result),"amount_cents"));
        Map<String,Object> booking=db.store.required("select * from fy_trip_booking where id=11");
        assertEquals("REFUNDING",booking.get("status"));assertNull(booking.get("active_key"));assertEquals(5,number(booking,"version"));
        assertEquals(rules,booking.get("rules_snapshot"));assertEquals(0,number(booking,"refund_fee_cents"));
        assertEquals("APPROVED",db.store.required("select status from fy_trip_refund_request").get("status"));
        verify(business).audit(eq("staff-test"),eq("ADMIN_FULL_REFUND"),eq(11L),contains("13800"));
    }
    @Test void previewDoesNotExposeIdentityOrPaymentCredentials(){
        String result=service.preview(11).toString();
        for(String privateValue:Arrays.asList("never-expose","WX_TRANSACTION","member_id","rules_snapshot"))assertFalse(result.contains(privateValue));
        assertEquals("原微信付款账户",service.preview(11).get("refund_destination"));
        db.jdbc.update("update fy_business_payment set transaction_id='BAL_21'");
        assertEquals("原收益钱包余额",service.preview(11).get("refund_destination"));
    }
    @Test void confirmationReasonAmountVersionAndOrderNumberMustMatch(){
        for(String field:Arrays.asList("confirmed","reason","expected_amount_cents","expected_version","booking_no")){
            Map<String,Object> input=body();input.put(field,field.equals("confirmed")?false:field.equals("reason")?" ":field.equals("booking_no")?"OTHER":field.equals("expected_version")?3L:13700L);
            assertThrows(ServiceException.class,()->service.refund(11,input,"staff"));untouched();
        }
    }
    @Test void unpaidAndMismatchedPaymentCannotBeRefunded(){
        db.jdbc.update("update fy_business_payment set status='READY'");assertEquals(false,service.preview(11).get("can_refund"));
        assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
        db.jdbc.update("update fy_business_payment set status='PAID',member_id=10");
        assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
    }
    @Test void settledCompletedAndRewardedBookingsAreProtected(){
        db.jdbc.update("insert into fy_trip_settlement values(3)");assertFalse(flag(service.preview(11),"can_refund"));
        assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
        db.jdbc.update("delete from fy_trip_settlement");db.jdbc.update("update fy_trip set status='COMPLETED'");
        assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
        db.jdbc.update("update fy_trip set status='FORMED'");db.jdbc.update("insert into fy_reward_task values(1,11)");
        assertFalse(flag(service.preview(11),"can_refund"));
        assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
    }
    @Test void pendingCustomerRequestBecomesFullRefundAndKeepsOriginalReason(){
        db.jdbc.update("insert into fy_trip_refund_request(booking_id,member_id,amount_cents,fee_cents,reason,status) values(11,9,8280,5520,'客户原说明','PENDING')");
        service.refund(11,body(),"staff");
        Map<String,Object> request=db.store.required("select * from fy_trip_refund_request");
        assertEquals(13800,number(request,"amount_cents"));assertEquals(0,number(request,"fee_cents"));assertEquals("客户原说明",request.get("reason"));
        assertTrue(text(request,"review_reason").contains("管理员全额"));
    }
    @Test void repeatedSubmissionReturnsSameRefundEvenWithOldVersion(){
        Map<String,Object> first=service.refund(11,body(),"staff"),again=service.refund(11,body(),"staff");
        assertEquals(refund(first).get("refund_no"),refund(again).get("refund_no"));assertTrue(flag(again,"already_requested"));
        assertEquals(1,count("fy_business_refund"));assertEquals(1,count("fy_trip_cancel_request"));verify(business,times(1)).audit(anyString(),anyString(),anyLong(),anyString());
    }
    @Test void existingPartialRefundIsShownWithoutAnyTopUpOrSecondRefund(){
        db.jdbc.update("insert into fy_business_refund(refund_no,payment_id,amount_cents,status) values('RF_OLD',21,8280,'PROCESSING')");
        Map<String,Object> result=service.refund(11,body(),"staff");
        assertEquals(8280,number(refund(result),"amount_cents"));assertEquals(1,count("fy_business_refund"));assertEquals(0,count("fy_trip_cancel_request"));verifyNoInteractions(business);
    }
    @Test void failureRollsBackCancellationRequestAndRefundTogether(){
        doThrow(new IllegalStateException("audit unavailable")).when(business).audit(anyString(),anyString(),anyLong(),anyString());
        assertThrows(IllegalStateException.class,()->service.refund(11,body(),"staff"));untouched();assertEquals(0,count("fy_trip_refund_request"));
    }
    @Test void concurrentDoubleClickCreatesOnlyOneRefund() throws Exception {
        ExecutorService workers=Executors.newFixedThreadPool(2);CountDownLatch gate=new CountDownLatch(1);
        try{
            Callable<Map<String,Object>> task=()->{gate.await();return service.refund(11,body(),"staff");};
            Future<Map<String,Object>> first=workers.submit(task),second=workers.submit(task);gate.countDown();
            assertEquals(refund(first.get(10,TimeUnit.SECONDS)).get("refund_no"),refund(second.get(10,TimeUnit.SECONDS)).get("refund_no"));
            assertEquals(1,count("fy_business_refund"));assertEquals(1,count("fy_trip_refund_request"));
        }finally{workers.shutdownNow();}
    }

    private void realRefundLifecycle(){
        db.schema("alter table fy_business_payment add payment_no varchar(40) default 'PAY_LOCAL_TEST'",
            "alter table fy_business_refund add channel_id varchar(100)",
            "create table fy_operations_audit(actor varchar(50),action varchar(60),business_id bigint,detail varchar(500))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(300),page varchar(200))",
            "create table fy_member(member_id bigint primary key,withdrawable decimal(12,2),status varchar(1),del_flag varchar(1))",
            "create table fy_wallet_ledger(event_key varchar(100) unique,member_id bigint,delta_cents bigint,kind varchar(40),business_id bigint)");
        business=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
        service=db.transactional(new AdminBookingRefunds(db.store,business));
    }
    private Map<String,Object> channelResult(String refundNo,String status,long cents){return map("out_refund_no",refundNo,"out_trade_no","PAY_LOCAL_TEST","refund_id","CHANNEL_LOCAL_TEST","status",status,"amount",map("refund",cents,"total",13800L));}
    @Test void administratorRefundReachesSuccessOnlyAfterMatchingChannelConfirmation(){
        realRefundLifecycle();Map<String,Object> queued=refund(service.refund(11,body(),"staff"));long id=number(queued,"id");String no=text(queued,"refund_no");
        WechatPayChannel channel=mock(WechatPayChannel.class);OperationsPayments payments=new OperationsPayments(db.store,business,channel,db.manager);
        when(channel.call("GET","/v3/refund/domestic/refunds/"+no,null)).thenReturn(map("not_found",true));
        when(channel.call(eq("POST"),eq("/v3/refund/domestic/refunds"),any())).thenAnswer(call->{Map<String,Object> sent=call.getArgument(2);assertEquals(no,sent.get("out_refund_no"));assertEquals("PAY_LOCAL_TEST",sent.get("out_trade_no"));return channelResult(no,"PROCESSING",13800);});
        payments.refund(id);assertEquals("REFUNDING",service.preview(11).get("booking_status"));assertEquals("PROCESSING",refund(service.preview(11)).get("status"));
        assertEquals(0,count("fy_member_notice"));assertEquals(1,count("fy_operations_audit"));
        when(channel.call("GET","/v3/refund/domestic/refunds/"+no,null)).thenReturn(channelResult(no,"SUCCESS",13800));
        payments.refund(id);payments.refund(id);
        assertEquals("REFUNDED",service.preview(11).get("booking_status"));assertEquals("SUCCESS",refund(service.preview(11)).get("status"));
        assertEquals(1,count("fy_member_notice"));assertEquals(1,count("fy_business_refund"));
        verify(channel,times(1)).call(eq("POST"),anyString(),any());
    }
    @Test void balancePaidOrderReturnsToOriginalWalletOnlyOnce(){
        realRefundLifecycle();db.jdbc.update("insert into fy_member values(9,10.00,'0','0')");db.jdbc.update("update fy_business_payment set transaction_id='BAL_21'");
        Map<String,Object> queued=refund(service.refund(11,body(),"staff"));WechatPayChannel channel=mock(WechatPayChannel.class);
        OperationsPayments payments=new OperationsPayments(db.store,business,channel,db.manager);
        payments.refund(number(queued,"id"));payments.refund(number(queued,"id"));service.refund(11,body(),"staff");
        assertEquals(new java.math.BigDecimal("148.00"),db.jdbc.queryForObject("select withdrawable from fy_member where member_id=9",java.math.BigDecimal.class));
        assertEquals(1,count("fy_wallet_ledger"));assertEquals(1,count("fy_member_notice"));assertEquals(1,count("fy_operations_audit"));assertEquals("REFUNDED",service.preview(11).get("booking_status"));
        verifyNoInteractions(channel);
    }
    @Test void incorrectChannelAmountCannotFinishAnAdministratorRefund(){
        realRefundLifecycle();Map<String,Object> queued=refund(service.refund(11,body(),"staff"));String no=text(queued,"refund_no");
        WechatPayChannel channel=mock(WechatPayChannel.class);OperationsPayments payments=new OperationsPayments(db.store,business,channel,db.manager);
        when(channel.call("GET","/v3/refund/domestic/refunds/"+no,null)).thenReturn(channelResult(no,"SUCCESS",13799));
        assertThrows(ServiceException.class,()->payments.refund(number(queued,"id")));
        assertEquals("REFUNDING",service.preview(11).get("booking_status"));assertEquals("PENDING",refund(service.preview(11)).get("status"));assertEquals(0,count("fy_member_notice"));
        when(channel.call("GET","/v3/refund/domestic/refunds/"+no,null)).thenReturn(channelResult(no,"SUCCESS",13800));payments.refund(number(queued,"id"));
        assertEquals("SUCCESS",refund(service.preview(11)).get("status"));verify(channel,never()).call(eq("POST"),anyString(),any());
    }
    @Test void cancelledBookingWithRejectedApplicationCanBeFullyRefunded(){
        db.jdbc.update("update fy_trip_booking set status='CANCELLED',active_key=null,refund_fee_cents=5520");
        db.jdbc.update("insert into fy_trip_cancel_request(booking_id,member_id,reason) values(11,9,'客户取消')");
        db.jdbc.update("insert into fy_trip_refund_request(booking_id,member_id,amount_cents,fee_cents,reason,status) values(11,9,8280,5520,'客户说明','REJECTED')");
        assertTrue(flag(service.preview(11),"can_refund"));service.refund(11,body(),"staff");assertEquals(1,count("fy_trip_cancel_request"));
        assertEquals("客户取消",db.jdbc.queryForObject("select reason from fy_trip_cancel_request",String.class));assertEquals(13800,number(refund(service.preview(11)),"amount_cents"));
    }
    @Test void noPaymentZeroPaymentClosedTripAndExcessiveReasonAreRejected(){
        Map<String,Object> input=body();input.put("reason",String.join("",Collections.nCopies(81,"字")));assertThrows(ServiceException.class,()->service.refund(11,input,"staff"));untouched();
        db.jdbc.update("update fy_trip set status='FAILED'");assertFalse(flag(service.preview(11),"can_refund"));assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
        db.jdbc.update("update fy_trip set status='OPEN'");db.jdbc.update("update fy_business_payment set amount_cents=0");assertFalse(flag(service.preview(11),"can_refund"));assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
        db.jdbc.update("delete from fy_business_payment");assertFalse(flag(service.preview(11),"can_refund"));assertThrows(ServiceException.class,()->service.refund(11,body(),"staff"));untouched();
    }
}
