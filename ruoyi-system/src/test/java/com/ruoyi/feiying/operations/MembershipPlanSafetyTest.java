package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.TransactionTemplate;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

/** Uses actual local SQL, transactions and competing connections, never a configured server. */
class MembershipPlanSafetyTest {
    RegressionDatabase db;
    OperationsService service;
    OperationsAdmin admin;

    @BeforeEach void setup() {
        db=new RegressionDatabase();
        db.schema(
            "create table fy_member(member_id bigint primary key,nick_name varchar(30),real_name varchar(30),phone varchar(20),withdrawable decimal(18,2),status varchar(1),del_flag varchar(1))",
            "create table fy_member_plan(id bigint auto_increment primary key,name varchar(60),price_cents bigint,valid_days int,lifetime boolean,rank_no int,consumption_cents bigint,discount_bps int,activity_ids varchar(1000),benefits varchar(4000),enabled boolean,shop_product_ids varchar(1000),shop_discount_bps int,gift_text varchar(2000))",
            "create table fy_member_purchase(id bigint auto_increment primary key,member_id bigint,plan_id bigint,request_id varchar(64),price_cents bigint,valid_days int,lifetime boolean,status varchar(24) default 'UNPAID',expires_at timestamp,unique(member_id,request_id))",
            "create table fy_business_payment(id bigint auto_increment primary key,payment_no varchar(40) unique,member_id bigint,kind varchar(24),business_id bigint,amount_cents bigint,status varchar(24) default 'UNPAID',transaction_id varchar(100) unique,expires_at timestamp,paid_at timestamp,unique(kind,business_id))",
            "create table fy_business_refund(id bigint auto_increment primary key,refund_no varchar(40) unique,payment_id bigint unique,amount_cents bigint,reason varchar(200),status varchar(24) default 'PENDING',channel_id varchar(100),error_message varchar(500),update_time timestamp)",
            "create table fy_wallet_ledger(event_key varchar(100) unique,member_id bigint,delta_cents bigint,kind varchar(30),business_id bigint)",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(500),page varchar(200))",
            "create table fy_operations_audit(actor varchar(50),action varchar(50),business_id bigint,detail varchar(500))");
        db.jdbc.update("insert into fy_member values(1,'会员一','','',500,'0','0'),(2,'会员二','','',500,'0','0')");
        db.jdbc.update("insert into fy_member_plan values(7,'年卡',9900,365,false,2,0,9000,'','原权益',true,'',8000,'')");
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
        admin=db.transactional(new OperationsAdmin(db.store,service));
    }
    Map<String,Object> edit(boolean enabled) {
        return map("id",7L,"name","年卡","price_cents",9900L,"valid_days",365L,"lifetime",false,"rank_no",2L,"consumption_cents",0L,"discount_bps",9000L,"activity_ids","","benefits","修改后的权益","enabled",enabled,"shop_product_ids","","shop_discount_bps",8000L,"gift_text","");
    }
    Map<String,Object> buy(String request) { return service.purchase(1,map("plan_id",7L,"request_id",request)); }
    Map<String,Object> payment(long purchase) { return db.store.required("select * from fy_business_payment where kind='MEMBERSHIP' and business_id=?",purchase); }
    void pay(long purchase) { Map<String,Object> p=payment(purchase);service.paid(text(p,"payment_no"),"WX_TEST_"+purchase,number(p,"amount_cents")); }
    String purchaseStatus(long id) { return text(db.store.required("select status from fy_member_purchase where id=?",id),"status"); }

    @Test void unpaidPurchasePreventsDisablingOrRewritingPromisedBenefits() {
        buy("pending-plan-1");
        assertThrows(ServiceException.class,()->admin.save("plans",edit(false),"admin"));
        assertThrows(ServiceException.class,()->admin.save("plans",edit(true),"admin"));
        assertTrue(flag(db.store.required("select * from fy_member_plan where id=7"),"enabled"));
        assertEquals("原权益",text(db.store.required("select * from fy_member_plan where id=7"),"benefits"));
    }
    @Test void paidPurchaseStillProtectsHistoricalRights() {
        Map<String,Object> purchase=buy("paid-plan-1");pay(number(purchase,"id"));
        assertThrows(ServiceException.class,()->admin.save("plans",edit(false),"admin"));
    }
    @Test void ExpiredButUnconfirmedChannelOrderStillProtectsPlan() {
        Map<String,Object> purchase=buy("uncertain-plan-1");
        db.jdbc.update("update fy_business_payment set status='CREATING',expires_at=?",now().minusHours(1));
        assertThrows(ServiceException.class,()->admin.save("plans",edit(false),"admin"));
        assertEquals("UNPAID",purchaseStatus(number(purchase,"id")));
    }
    @Test void verifiedCancellationAllowsUnsoldPlanMaintenance() {
        Map<String,Object> purchase=buy("cancelled-plan-1");
        service.cancelClosedPayment(number(payment(number(purchase,"id")),"id"));
        assertEquals("CANCELLED",purchaseStatus(number(purchase,"id")));
        assertDoesNotThrow(()->admin.save("plans",edit(false),"admin"));
        assertFalse(flag(db.store.required("select * from fy_member_plan where id=7"),"enabled"));
    }
    @Test void latePaymentAfterCancellationQueuesRefundInsteadOfActivatingChangedPlan() {
        Map<String,Object> purchase=buy("late-plan-1");long id=number(purchase,"id");
        service.cancelClosedPayment(number(payment(id),"id"));
        admin.save("plans",edit(false),"admin");
        pay(id);pay(id);
        assertEquals("CANCELLED",purchaseStatus(id));
        assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
        assertEquals(9900,db.store.count("select amount_cents from fy_business_refund"));
        assertEquals(0,db.store.count("select count(*) from fy_member_notice where kind='MEMBERSHIP'"));
    }
    @Test void previouslyDisabledPlanCannotConsumePaymentWithoutBenefitsOrRefund() {
        Map<String,Object> purchase=buy("legacy-disabled-plan-1");long id=number(purchase,"id");
        db.jdbc.update("update fy_member_plan set enabled=false where id=7");
        pay(id);pay(id);
        assertEquals("CANCELLED",purchaseStatus(id));
        assertEquals(1,db.store.count("select count(*) from fy_business_refund"));
        assertEquals(0,db.store.count("select count(*) from fy_member_notice where kind='MEMBERSHIP'"));
    }
    @Test void completedCompensatingRefundReturnsMoneyAndNotifiesOnlyOnce() {
        long id=number(buy("balance-refund-plan-1"),"id");
        db.jdbc.update("update fy_member_plan set enabled=false where id=7");
        service.balancePayment(1,"MEMBERSHIP",id);
        assertEquals(401,db.store.count("select withdrawable from fy_member where member_id=1"));
        Map<String,Object> refund=db.store.required("select * from fy_business_refund");
        assertThrows(ServiceException.class,()->service.refunded(text(refund,"refund_no"),"BAD_AMOUNT",1));
        service.balanceRefund(number(refund,"id"));service.balanceRefund(number(refund,"id"));
        assertEquals(500,db.store.count("select withdrawable from fy_member where member_id=1"));
        assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger where kind='BALANCE_REFUND'"));
        assertEquals("CANCELLED",purchaseStatus(id));
        assertEquals("SUCCESS",text(db.store.required("select * from fy_business_refund"),"status"));
        assertEquals(1,db.store.count("select count(*) from fy_member_notice where event_key=?","membership-refunded:"+refund.get("id")));
    }
    @Test void purchaseWaitsForConcurrentPlanEditAndRechecksAvailability() throws Exception {
        ExecutorService executor=Executors.newSingleThreadExecutor();
        CountDownLatch started=new CountDownLatch(1);List<Future<?>> futures=new ArrayList<>();
        try {
            new TransactionTemplate(db.manager).execute(status->{
                db.store.required("select id from fy_member_plan where id=7 for update");
                Future<?> pending=executor.submit(()->{started.countDown();return buy("racing-edit-plan-1");});futures.add(pending);
                try {assertTrue(started.await(3,TimeUnit.SECONDS));assertThrows(TimeoutException.class,()->pending.get(200,TimeUnit.MILLISECONDS));}
                catch(InterruptedException e){throw new RuntimeException(e);}
                admin.save("plans",edit(false),"admin");return null;
            });
            ExecutionException failure=assertThrows(ExecutionException.class,()->futures.get(0).get(5,TimeUnit.SECONDS));
            assertTrue(failure.getCause() instanceof ServiceException);
            assertEquals(0,db.store.count("select count(*) from fy_member_purchase"));
        } finally {executor.shutdownNow();}
    }
    @Test void adminWaitsForConcurrentPurchaseThenRejectsRightsChange() throws Exception {
        ExecutorService executor=Executors.newSingleThreadExecutor();CountDownLatch started=new CountDownLatch(1);List<Future<?>> futures=new ArrayList<>();
        try {
            new TransactionTemplate(db.manager).execute(status->{
                buy("racing-purchase-plan-1");
                Future<?> change=executor.submit(()->{started.countDown();admin.save("plans",edit(false),"admin");});futures.add(change);
                try {assertTrue(started.await(3,TimeUnit.SECONDS));assertThrows(TimeoutException.class,()->change.get(200,TimeUnit.MILLISECONDS));}
                catch(InterruptedException e){throw new RuntimeException(e);}
                return null;
            });
            ExecutionException failure=assertThrows(ExecutionException.class,()->futures.get(0).get(5,TimeUnit.SECONDS));
            assertTrue(failure.getCause() instanceof ServiceException);
            assertEquals(1,db.store.count("select count(*) from fy_member_purchase where status='UNPAID'"));
            assertTrue(flag(db.store.required("select * from fy_member_plan where id=7"),"enabled"));
        } finally {executor.shutdownNow();}
    }
}
