package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class LegacySignupPaymentTest {
    RegressionDatabase db;
    OperationsService service;
    OperationsPayments payments;
    WechatPayChannel channel;
    @BeforeEach void setup() {
        db = new RegressionDatabase();
        db.schema(
            "create table fy_member(member_id bigint primary key,nick_name varchar(20),real_name varchar(20),phone varchar(20),withdrawable decimal(18,2),status varchar(1),del_flag varchar(1))",
            "create table fy_member_wechat(app_id varchar(50),member_id bigint,open_id varchar(50))",
            "create table fy_activity(activity_id bigint primary key,joined int,capacity int,status varchar(1),del_flag varchar(1),recruit_status varchar(20),recruit_closed_manually tinyint not null default 0)",
            "create table fy_signup(signup_id bigint primary key,member_id bigint,activity_id bigint,people_num int,amount decimal(18,2),signup_status varchar(20),del_flag varchar(1),update_by varchar(50),update_time timestamp)",
            "create table fy_business_payment(id bigint auto_increment primary key,payment_no varchar(40) unique,member_id bigint,kind varchar(24),business_id bigint,amount_cents bigint,status varchar(24) default 'UNPAID',transaction_id varchar(100) unique,prepay_id varchar(100),expires_at timestamp,paid_at timestamp,unique(kind,business_id))",
            "create table fy_business_refund(id bigint auto_increment primary key,refund_no varchar(40) unique,payment_id bigint unique,amount_cents bigint,reason varchar(200),status varchar(24) default 'PENDING',channel_id varchar(100),error_message varchar(500),update_time timestamp)",
            "create table fy_signup_refund_request(id bigint auto_increment primary key,signup_id bigint unique,member_id bigint,payment_id bigint unique,amount_cents bigint,reason varchar(500),status varchar(24) default 'PENDING',review_reason varchar(500),create_time timestamp default current_timestamp,reviewed_at timestamp)",
            "create table fy_operations_audit(actor varchar(50),action varchar(50),business_id bigint,detail varchar(500))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(500),page varchar(200))");
        db.jdbc.update("insert into fy_member values(1,'测试','','',0,'0','0'),(2,'另一用户','','',0,'0','0')");
        db.jdbc.update("insert into fy_member_wechat values('APP',1,'OPEN1'),('APP',2,'OPEN2')");
        db.jdbc.update("insert into fy_activity values(10,2,20,'0','0','招募中',0)");
        db.jdbc.update("insert into fy_signup values(8,1,10,2,100.00,'待付款','0',null,null)");
        service = db.transactional(new OperationsService(db.store, mock(MemberIdentityService.class)));
        channel = mock(WechatPayChannel.class);
        when(channel.appId()).thenReturn("APP"); when(channel.merchant()).thenReturn("MERCHANT");
        when(channel.setting(anyString())).thenReturn("https://example.invalid/notify");
        when(channel.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any())).thenReturn(map("prepay_id","PREPAY1"));
        when(channel.client("PREPAY1")).thenReturn(map("package","prepay_id=PREPAY1"));
        payments = new OperationsPayments(db.store,service,channel,db.manager);
    }
    Map<String,Object> payment() { return db.store.required("select * from fy_business_payment where kind='SIGNUP' and business_id=8"); }
    String signupStatus() { return text(db.store.required("select signup_status from fy_signup where signup_id=8"),"signup_status"); }
    Map<String,Object> success(long amount) { return map("appid","APP","mchid","MERCHANT","trade_state","SUCCESS","out_trade_no",payment().get("payment_no"),"transaction_id","WX1","amount",map("currency","CNY","total",amount)); }

    @Test void preparesExistingSignupAtStoredAmountAndReusesOriginalPrepay() {
        payments.prepare(1,"SIGNUP",8); payments.prepare(1,"SIGNUP",8);
        assertEquals(1,db.store.count("select count(*) from fy_business_payment"));
        assertEquals(10000,number(payment(),"amount_cents")); assertEquals("READY",text(payment(),"status"));
        verify(channel,times(1)).call(eq("POST"),eq("/v3/pay/transactions/jsapi"),argThat(body -> number(object(json(body.get("amount"))),"total") == 10000));
        assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
    }
    @Test void concurrentClicksCreateOnlyOnePaymentAndOneChannelOrder() throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        try {
            Future<?> first=executor.submit(()->payments.prepare(1,"SIGNUP",8));
            Future<?> second=executor.submit(()->payments.prepare(1,"SIGNUP",8));
            first.get(10,TimeUnit.SECONDS);second.get(10,TimeUnit.SECONDS);
            assertEquals(1,db.store.count("select count(*) from fy_business_payment"));
            verify(channel,times(1)).call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any());
        } finally {executor.shutdownNow();}
    }
    @Test void onlyOwnerCanPrepareOrReadState() {
        assertThrows(ServiceException.class,()->payments.prepare(2,"SIGNUP",8));
        assertThrows(ServiceException.class,()->service.signupPayment(2,8));
        verify(channel,never()).call(anyString(),anyString(),any());
        assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
    }
    @Test void stateReadDoesNotCreatePaymentAndPreparationLocksRoster() {
        assertTrue((Boolean)service.signupPayment(1,8).get("canEditPeople"));
        assertTrue((Boolean)service.signupPayment(1,8).get("canCancel"));
        assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
        payments.prepare(1,"SIGNUP",8);
        assertFalse((Boolean)service.signupPayment(1,8).get("canEditPeople"));
        assertTrue((Boolean)service.signupPayment(1,8).get("canCancel"));
    }
    @Test void unpreparedSignupCanCancelWithoutPaymentOrChannelAndRetryIsIdempotent() {
        db.jdbc.update("delete from fy_member_wechat");
        payments.cancel(1,"SIGNUP",8);payments.cancel(1,"SIGNUP",8);
        assertEquals("已取消",signupStatus());
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
        assertFalse((Boolean)service.signupPayment(1,8).get("canCancel"));
        verifyNoInteractions(channel);
    }
    @Test void unpreparedCancellationRejectsOtherMembersAndMissingSignups() {
        assertThrows(ServiceException.class,()->payments.cancel(2,"SIGNUP",8));
        assertThrows(ServiceException.class,()->payments.cancel(1,"SIGNUP",999));
        assertEquals("待付款",signupStatus());
        assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
        verifyNoInteractions(channel);
    }
    @Test void unpreparedCancellationCannotCancelOfflinePaidOrCompletedSignup() {
        for(String status:Arrays.asList("进行中","已完成","退款中","已退款")) {
            db.jdbc.update("update fy_signup set signup_status=? where signup_id=8",status);
            assertThrows(ServiceException.class,()->payments.cancel(1,"SIGNUP",8));
            assertEquals(status,signupStatus());
            assertFalse((Boolean)service.signupPayment(1,8).get("canCancel"));
        }
        assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        verifyNoInteractions(channel);
    }
    @Test void unpreparedCancellationRollsBackWhenReservedSeatsAreInconsistent() {
        db.jdbc.update("update fy_activity set joined=1 where activity_id=10");
        assertThrows(ServiceException.class,()->payments.cancel(1,"SIGNUP",8));
        assertEquals("待付款",signupStatus());
        assertEquals(1,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
        verifyNoInteractions(channel);
    }
    @Test void concurrentUnpreparedCancellationOnlyReleasesSeatsOnce() throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        try {
            Callable<Void> cancel=()->{assertTrue(start.await(5,TimeUnit.SECONDS));payments.cancel(1,"SIGNUP",8);return null;};
            Future<Void> first=executor.submit(cancel),second=executor.submit(cancel);start.countDown();
            first.get(10,TimeUnit.SECONDS);second.get(10,TimeUnit.SECONDS);
            assertEquals("已取消",signupStatus());
            assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
            assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
            verifyNoInteractions(channel);
        } finally {start.countDown();executor.shutdownNow();}
    }
    @Test void cancellationWinningBeforeConcurrentPreparationPreventsChannelOrder() throws Exception {
        ExecutorService executor=Executors.newSingleThreadExecutor();
        CountDownLatch preparing=new CountDownLatch(1),continuePrepare=new CountDownLatch(1);
        doAnswer(invocation->{preparing.countDown();assertTrue(continuePrepare.await(5,TimeUnit.SECONDS));return null;}).when(channel).ready();
        try {
            Future<?> prepare=executor.submit(()->payments.prepare(1,"SIGNUP",8));
            assertTrue(preparing.await(5,TimeUnit.SECONDS));payments.cancel(1,"SIGNUP",8);continuePrepare.countDown();
            ExecutionException rejected=assertThrows(ExecutionException.class,()->prepare.get(10,TimeUnit.SECONDS));
            assertTrue(rejected.getCause() instanceof ServiceException);
            assertEquals("已取消",signupStatus());
            assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
            assertEquals(0,db.store.count("select count(*) from fy_business_payment"));
            verify(channel,never()).call(anyString(),anyString(),any());
        } finally {continuePrepare.countDown();executor.shutdownNow();}
    }
    @Test void concurrentPreparationWinningRequiresChannelClosureBeforeSeatRelease() throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        CountDownLatch creating=new CountDownLatch(1),continuePrepare=new CountDownLatch(1),cancelling=new CountDownLatch(1);
        when(channel.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any())).thenAnswer(invocation->{creating.countDown();assertTrue(continuePrepare.await(5,TimeUnit.SECONDS));return map("prepay_id","PREPAY1");});
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","NOTPAY"));
        when(channel.call(eq("POST"),endsWith("/close"),any())).thenReturn(map());
        try {
            Future<?> prepare=executor.submit(()->payments.prepare(1,"SIGNUP",8));
            assertTrue(creating.await(5,TimeUnit.SECONDS));
            Future<?> cancel=executor.submit(()->{cancelling.countDown();payments.cancel(1,"SIGNUP",8);});
            assertTrue(cancelling.await(5,TimeUnit.SECONDS));
            assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
            continuePrepare.countDown();prepare.get(10,TimeUnit.SECONDS);cancel.get(10,TimeUnit.SECONDS);
            assertEquals("已取消",signupStatus());assertEquals("CLOSED",text(payment(),"status"));
            assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
            assertEquals(1,db.store.count("select count(*) from fy_business_payment"));
            verify(channel,times(1)).call(eq("POST"),endsWith("/close"),any());
        } finally {continuePrepare.countDown();executor.shutdownNow();}
    }
    @Test void verifiedSuccessIsIdempotentAndDoesNotAddSeatsAgain() {
        payments.prepare(1,"SIGNUP",8); payments.acceptPayment(success(10000)); payments.acceptPayment(success(10000));
        assertEquals("进行中",signupStatus()); assertEquals("PAID",text(payment(),"status"));
        assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice"));
    }
    @Test void wrongAmountOrMerchantDoesNotMarkPaid() {
        payments.prepare(1,"SIGNUP",8);
        assertThrows(ServiceException.class,()->payments.acceptPayment(success(9999)));
        Map<String,Object> wrong=success(10000);wrong.put("mchid","OTHER");
        assertThrows(ServiceException.class,()->payments.acceptPayment(wrong));
        assertEquals("待付款",signupStatus()); assertEquals("READY",text(payment(),"status"));
    }
    @Test void uncertainChannelRequestRemainsLockedAndUsesOriginalOrderOnRetry() {
        when(channel.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any())).thenThrow(new ServiceException("网络超时"));
        assertThrows(ServiceException.class,()->payments.prepare(1,"SIGNUP",8));
        String number=text(payment(),"payment_no");assertEquals("CREATING",text(payment(),"status"));
        when(channel.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any())).thenReturn(map("prepay_id","PREPAY1"));
        payments.prepare(1,"SIGNUP",8);assertEquals(number,text(payment(),"payment_no"));
    }
    @Test void failedCloseDoesNotReleaseSeatsAndConfirmedCloseOnlyReleasesOnce() {
        payments.prepare(1,"SIGNUP",8);
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","NOTPAY"));
        when(channel.call(eq("POST"),endsWith("/close"),any())).thenThrow(new ServiceException("关闭未确认"));
        assertThrows(ServiceException.class,()->payments.cancel(1,"SIGNUP",8));
        assertEquals("待付款",signupStatus()); assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        when(channel.call(eq("POST"),endsWith("/close"),any())).thenReturn(map());
        payments.cancel(1,"SIGNUP",8);payments.cancel(1,"SIGNUP",8);
        assertEquals("已取消",signupStatus());assertEquals("CLOSED",text(payment(),"status"));
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
    }
    @Test void closingUnpaidSignupDoesNotReopenManuallyEndedActivity() {
        payments.prepare(1,"SIGNUP",8);
        db.jdbc.update("update fy_activity set recruit_status='已结束',recruit_closed_manually=1 where activity_id=10");
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","NOTPAY"));
        when(channel.call(eq("POST"),endsWith("/close"),any())).thenReturn(map());
        payments.cancel(1,"SIGNUP",8);payments.cancel(1,"SIGNUP",8);
        assertEquals("已取消",signupStatus());
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals("已结束",text(db.store.required("select recruit_status from fy_activity where activity_id=10"),"recruit_status"));
    }
    @Test void closingUnpaidSignupReopensCapacityFilledActivityOnce() {
        payments.prepare(1,"SIGNUP",8);
        db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束' where activity_id=10");
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","CLOSED"));
        payments.cancel(1,"SIGNUP",8);payments.cancel(1,"SIGNUP",8);
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals("即将满员",text(db.store.required("select recruit_status from fy_activity where activity_id=10"),"recruit_status"));
    }
    @Test void cancellationWithoutPaymentKeepsManualClosureEvenWhenPreviouslyFull() {
        db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束',recruit_closed_manually=1 where activity_id=10");
        payments.cancel(1,"SIGNUP",8);
        assertEquals("已取消",signupStatus());
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals("已结束",text(db.store.required("select recruit_status from fy_activity where activity_id=10"),"recruit_status"));
        verifyNoInteractions(channel);
    }
    @Test void channelCancellationKeepsManualClosureEvenWhenPreviouslyFull() {
        payments.prepare(1,"SIGNUP",8);
        db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束',recruit_closed_manually=1 where activity_id=10");
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","CLOSED"));
        payments.cancel(1,"SIGNUP",8);
        assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals("已结束",text(db.store.required("select recruit_status from fy_activity where activity_id=10"),"recruit_status"));
    }
    @Test void cancellationWithoutPaymentReopensAutomaticCapacityClosure() {
        db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束',recruit_closed_manually=0 where activity_id=10");
        payments.cancel(1,"SIGNUP",8);
        assertEquals("即将满员",text(db.store.required("select recruit_status from fy_activity where activity_id=10"),"recruit_status"));
        assertEquals(0,db.store.count("select recruit_closed_manually from fy_activity where activity_id=10"));
    }
    @Test void cancellationFindingPaidOrderKeepsSeatsAndAppliesPayment() {
        payments.prepare(1,"SIGNUP",8);
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(success(10000));
        payments.cancel(1,"SIGNUP",8);
        assertEquals("进行中",signupStatus());assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        verify(channel,never()).call(eq("POST"),endsWith("/close"),any());
    }
    @Test void delayedPaymentAfterClosedBookingQueuesRefundInsteadOfRestoringSeats() {
        payments.prepare(1,"SIGNUP",8);
        when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","CLOSED"));
        payments.cancel(1,"SIGNUP",8);payments.acceptPayment(success(10000));payments.acceptPayment(success(10000));
        assertEquals("已取消",signupStatus());assertEquals(0,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
        assertEquals(10000,db.store.count("select amount_cents from fy_business_refund"));
    }
    @Test void zeroAmountIsConfirmedWithoutWechatCharge() {
        db.jdbc.update("update fy_signup set amount=0 where signup_id=8");
        assertEquals(true,payments.prepare(1,"SIGNUP",8).get("completed"));
        assertEquals("进行中",signupStatus()); verify(channel,never()).call(anyString(),anyString(),any());
    }
    @Test void expiredPaymentCannotObtainPrepayAgain() {
        payments.prepare(1,"SIGNUP",8);
        db.jdbc.update("update fy_business_payment set expires_at=dateadd('MINUTE',-1,current_timestamp)");
        assertThrows(ServiceException.class,()->payments.prepare(1,"SIGNUP",8));
        verify(channel,times(1)).call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any());
    }
    void markPaid() { payments.prepare(1,"SIGNUP",8); payments.acceptPayment(success(10000)); }
    Map<String,Object> requestRefund() { return service.requestSignupRefund(1,8,map("agreed",true,"reason","行程有变")); }
    Map<String,Object> refund() { return db.store.required("select * from fy_business_refund"); }
    @Test void refundNeedsPaidOwnerConsentAndReasonAndUsesOriginalAmount() {
        assertThrows(ServiceException.class,()->requestRefund());
        markPaid();
        assertThrows(ServiceException.class,()->service.requestSignupRefund(2,8,map("agreed",true,"reason","行程有变")));
        assertThrows(ServiceException.class,()->service.requestSignupRefund(1,8,map("reason","行程有变")));
        assertThrows(ServiceException.class,()->service.requestSignupRefund(1,8,map("agreed",true,"reason","退")));
        assertEquals(0,db.store.count("select count(*) from fy_signup_refund_request"));
        Map<String,Object> r=service.requestSignupRefund(1,8,map("agreed",true,"reason","行程有变","amount_cents",999999));
        assertEquals(10000,number(r,"amount_cents"));assertEquals("PENDING",text(r,"status"));
        assertEquals("进行中",signupStatus());assertEquals(2,db.store.count("select joined from fy_activity"));
        assertEquals(false,service.signupPayment(1,8).get("canRequestRefund"));
    }
    @Test void parallelRefundRequestsAndApprovalsOnlyReleaseAndQueueOnce() throws Exception {
        markPaid();ExecutorService executor=Executors.newFixedThreadPool(2);
        try {
            Future<Map<String,Object>> a=executor.submit(this::requestRefund),b=executor.submit(this::requestRefund);
            long id=number(a.get(10,TimeUnit.SECONDS),"id");assertEquals(id,number(b.get(10,TimeUnit.SECONDS),"id"));
            Future<?> c=executor.submit(()->service.reviewSignupRefund(id,true,"同意","admin")),d=executor.submit(()->service.reviewSignupRefund(id,true,"同意","admin"));
            c.get(10,TimeUnit.SECONDS);d.get(10,TimeUnit.SECONDS);
            assertEquals("退款中",signupStatus());assertEquals(0,db.store.count("select joined from fy_activity"));
            assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
            assertEquals(1,db.store.count("select count(*) from fy_operations_audit"));
        } finally {executor.shutdownNow();}
    }
    @Test void rejectionKeepsSeatsAndAllowsReasonedReapplication() {
        markPaid();long id=number(requestRefund(),"id");
        assertThrows(ServiceException.class,()->service.reviewSignupRefund(id,false,"","admin"));
        service.reviewSignupRefund(id,false,"请补充情况","admin");
        assertEquals(true,service.signupPayment(1,8).get("canRequestRefund"));
        assertEquals("进行中",signupStatus());assertEquals(2,db.store.count("select joined from fy_activity"));
        assertEquals(0,db.store.count("select count(*) from fy_business_refund"));
        assertEquals(id,number(requestRefund(),"id"));
        assertEquals("PENDING",db.store.required("select status from fy_signup_refund_request").get("status"));
    }
    @Test void damagedAmountOrCapacityRollsBackApproval() {
        markPaid();long id=number(requestRefund(),"id");
        db.jdbc.update("update fy_signup_refund_request set amount_cents=1");
        assertThrows(ServiceException.class,()->service.reviewSignupRefund(id,true,"同意","admin"));
        db.jdbc.update("update fy_signup_refund_request set amount_cents=10000");db.jdbc.update("update fy_activity set joined=1");
        assertThrows(ServiceException.class,()->service.reviewSignupRefund(id,true,"同意","admin"));
        assertEquals("进行中",signupStatus());assertEquals(0,db.store.count("select count(*) from fy_business_refund"));
        assertEquals("PENDING",db.store.required("select status from fy_signup_refund_request").get("status"));
    }
    @Test void longestReviewReasonIsPreservedWithoutOverflowingNotification() {
        markPaid();long id=number(requestRefund(),"id");String reason="因".repeat(500);
        service.reviewSignupRefund(id,false,reason,"admin");
        assertEquals(reason,db.store.required("select review_reason from fy_signup_refund_request").get("review_reason"));
        assertEquals(500,text(db.store.required("select body from fy_member_notice where title='报名退款审核结果'"),"body").length());
        assertEquals("进行中",signupStatus());
    }
    @Test void approvalDoesNotReopenManuallyEndedActivity() {
        markPaid();db.jdbc.update("update fy_activity set recruit_status='已结束',recruit_closed_manually=1");
        service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");
        assertEquals("已结束",db.store.required("select recruit_status from fy_activity").get("recruit_status"));
    }
    @Test void refundApprovalKeepsManualClosureEvenWhenPreviouslyFull() {
        markPaid();db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束',recruit_closed_manually=1");
        service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");
        assertEquals("退款中",signupStatus());assertEquals(0,db.store.count("select joined from fy_activity"));
        assertEquals("已结束",db.store.required("select recruit_status from fy_activity").get("recruit_status"));
    }
    @Test void refundApprovalReopensAutomaticCapacityClosure() {
        markPaid();db.jdbc.update("update fy_activity set capacity=2,recruit_status='已结束',recruit_closed_manually=0");
        service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");
        assertEquals("退款中",signupStatus());assertEquals(0,db.store.count("select joined from fy_activity"));
        assertEquals("即将满员",db.store.required("select recruit_status from fy_activity").get("recruit_status"));
    }
    @Test void verifiedRefundCompletesSignupAndRepeatedCallbacksDoNotRestoreSeats() {
        markPaid();service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");
        String no=text(refund(),"refund_no");
        assertThrows(ServiceException.class,()->service.refunded(no,"WRONG",1));
        assertEquals("退款中",signupStatus());
        when(channel.call(eq("GET"),startsWith("/v3/refund/"),isNull())).thenReturn(map("out_refund_no",no,"out_trade_no",payment().get("payment_no"),"status","SUCCESS","refund_id","RF_CHANNEL","amount",map("refund",10000,"total",10000)));
        payments.refund(number(refund(),"id"));payments.refund(number(refund(),"id"));payments.acceptPayment(success(10000));
        assertEquals("已退款",signupStatus());assertEquals("SUCCESS",text(refund(),"status"));
        assertEquals(0,db.store.count("select joined from fy_activity"));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice where event_key like 'signup-refunded:%'"));
        assertEquals(false,service.signupPayment(1,8).get("canRequestRefund"));
    }
    @Test void failedOrUncertainRefundKeepsVisibleProcessingState() {
        markPaid();service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");
        when(channel.call(eq("GET"),startsWith("/v3/refund/"),isNull())).thenReturn(map("out_refund_no",refund().get("refund_no"),"out_trade_no",payment().get("payment_no"),"status","PROCESSING","amount",map("refund",10000,"total",10000)));
        payments.refund(number(refund(),"id"));assertEquals("退款中",signupStatus());assertEquals("PROCESSING",text(refund(),"status"));
        when(channel.call(eq("GET"),startsWith("/v3/refund/"),isNull())).thenThrow(new ServiceException("网络超时"));
        assertThrows(ServiceException.class,()->payments.refund(number(refund(),"id")));assertEquals("退款中",signupStatus());
    }
    @Test void delayedPaymentRefundDoesNotReleaseSeatsTwice() {
        payments.prepare(1,"SIGNUP",8);when(channel.call(eq("GET"),anyString(),isNull())).thenReturn(map("trade_state","CLOSED"));
        payments.cancel(1,"SIGNUP",8);payments.acceptPayment(success(10000));service.refunded(text(refund(),"refund_no"),"RF_LATE",10000);
        assertEquals("已退款",signupStatus());assertEquals(0,db.store.count("select joined from fy_activity"));
    }
    @Test void freeSignupCancellationNeedsNoExternalRefund() {
        db.jdbc.update("update fy_signup set amount=0");payments.prepare(1,"SIGNUP",8);
        service.reviewSignupRefund(number(requestRefund(),"id"),true,"同意","admin");payments.refund(number(refund(),"id"));
        assertEquals("已退款",signupStatus());verify(channel,never()).call(anyString(),anyString(),any());
    }
}
