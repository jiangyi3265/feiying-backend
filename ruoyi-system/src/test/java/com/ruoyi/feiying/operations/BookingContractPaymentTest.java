package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class BookingContractPaymentTest {
    RegressionDatabase db;OperationsService service;OperationsPayments payments;WechatPayChannel channel;
    final String hash=String.join("",Collections.nCopies(64,"a"));
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_member(member_id bigint primary key,nick_name varchar(30),real_name varchar(30),phone varchar(20),withdrawable decimal(18,2),status varchar(1),del_flag varchar(1))",
            "create table fy_member_wechat(app_id varchar(50),member_id bigint,open_id varchar(50))",
            "create table fy_trip(id bigint primary key,leader_id bigint,status varchar(20),deadline timestamp,min_people int,capacity int,formed_at timestamp,formed_by varchar(100),version int default 0)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,status varchar(20),people int,total_cents bigint,contract_snapshot varchar(2000),contract_file varchar(100),contract_hash varchar(64),acknowledged_at timestamp,expires_at timestamp,coupon_id bigint,version int default 0)",
            "create table fy_business_payment(id bigint primary key,payment_no varchar(40) unique,member_id bigint,kind varchar(24),business_id bigint,amount_cents bigint,status varchar(24),transaction_id varchar(100) unique,prepay_id varchar(100),expires_at timestamp,paid_at timestamp)",
            "create table fy_wallet_ledger(event_key varchar(100) unique,member_id bigint,delta_cents bigint,kind varchar(30),business_id bigint)",
            "create table fy_operations_audit(actor varchar(50),action varchar(60),business_id bigint,detail varchar(500))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(300),page varchar(200))");
        db.jdbc.update("insert into fy_member values(1,'测试','','',500,'0','0'),(2,'其他','','',500,'0','0')");
        db.jdbc.update("insert into fy_member_wechat values('APP',1,'OPEN1')");
        db.store.update("insert into fy_trip(id,leader_id,status,deadline,min_people,capacity) values(1,2,'OPEN',?,2,4)",now().plusDays(10));
        db.store.update("insert into fy_trip_booking(id,trip_id,member_id,status,people,total_cents,contract_snapshot,contract_hash,expires_at) values(1,1,1,'UNPAID',1,10000,'测试活动合同',?,?)",hash,now().plusMinutes(30));
        db.store.update("insert into fy_business_payment(id,payment_no,member_id,kind,business_id,amount_cents,status,expires_at) values(1,'PAY1',1,'BOOKING',1,10000,'UNPAID',?)",now().plusMinutes(30));
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
        channel=mock(WechatPayChannel.class);when(channel.appId()).thenReturn("APP");when(channel.merchant()).thenReturn("MERCHANT");when(channel.setting(anyString())).thenReturn("https://example.invalid/notify");
        when(channel.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any())).thenReturn(map("prepay_id","PREPAY1"));when(channel.client("PREPAY1")).thenReturn(map("package","prepay_id=PREPAY1"));
        payments=new OperationsPayments(db.store,service,channel,db.manager);
    }
    Map<String,Object> payment(){return db.store.required("select * from fy_business_payment where id=1");}
    Map<String,Object> booking(){return db.store.required("select * from fy_trip_booking where id=1");}
    void free(){db.jdbc.update("update fy_business_payment set amount_cents=0");db.jdbc.update("update fy_trip_booking set total_cents=0");}
    @Test void unacknowledgedTextOrPdfCannotDebitBalanceOrCreateWechatPayment(){
        for(boolean pdf:Arrays.asList(false,true)){
            if(pdf)db.jdbc.update("update fy_trip_booking set contract_snapshot='',contract_file='PDF1'");
            assertEquals("请先阅读并确认本次活动合同",assertThrows(ServiceException.class,()->service.balancePayment(1,"BOOKING",1)).getMessage());
            assertThrows(ServiceException.class,()->payments.prepare(1,"BOOKING",1));
            assertEquals("UNPAID",text(payment(),"status"));assertEquals(500,db.store.count("select withdrawable from fy_member where member_id=1"));assertEquals(0,db.store.count("select count(*) from fy_wallet_ledger"));
        }
        verify(channel,never()).call(anyString(),anyString(),any());
    }
    @Test void acknowledgementAllowsWechatButDoesNotFakePaymentSuccess(){
        service.acknowledge(1,1,hash);payments.prepare(1,"BOOKING",1);payments.prepare(1,"BOOKING",1);
        assertEquals("READY",text(payment(),"status"));assertEquals("UNPAID",text(booking(),"status"));verify(channel,times(1)).call(eq("POST"),eq("/v3/pay/transactions/jsapi"),any());
    }
    @Test void concurrentBalancePaymentChargesOnceAfterAcknowledgement() throws Exception {
        service.acknowledge(1,1,hash);ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
        try{List<Future<?>> calls=new ArrayList<>();for(int i=0;i<2;i++)calls.add(pool.submit(()->{try{start.await();service.balancePayment(1,"BOOKING",1);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new RuntimeException(e);}}));start.countDown();for(Future<?> f:calls)f.get(10,TimeUnit.SECONDS);}finally{pool.shutdownNow();}
        assertEquals("PAID",text(booking(),"status"));assertEquals(400,db.store.count("select withdrawable from fy_member where member_id=1"));assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger"));
    }
    @Test void zeroAmountContractCompletesOnceOnlyAfterAcknowledgement(){
        free();assertEquals("UNPAID",text(booking(),"status"));service.acknowledge(1,1,hash);service.acknowledge(1,1,hash);
        assertEquals("PAID",text(booking(),"status"));assertEquals("FREE_1",text(payment(),"transaction_id"));assertEquals(1,number(booking(),"version"));assertEquals(0,db.store.count("select count(*) from fy_wallet_ledger"));
    }
    @Test void wrongOwnerHashAndExpiredFreeBookingCannotConfirmOrPay(){
        free();assertThrows(ServiceException.class,()->service.acknowledge(2,1,hash));assertThrows(ServiceException.class,()->service.acknowledge(1,1,"wrong"));
        db.store.update("update fy_trip_booking set expires_at=?",now().minusSeconds(1));assertThrows(ServiceException.class,()->service.acknowledge(1,1,hash));assertNull(booking().get("acknowledged_at"));assertEquals("UNPAID",text(payment(),"status"));
    }
    @Test void bookingWithoutContractStillSupportsBalancePayment(){
        db.jdbc.update("update fy_trip_booking set contract_snapshot='',contract_file=null");service.balancePayment(1,"BOOKING",1);assertEquals("PAID",text(booking(),"status"));
    }
}
