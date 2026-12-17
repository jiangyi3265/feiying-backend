package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.service.MemberIdentityService;

class WithdrawalThresholdTest {
    RegressionDatabase db;OperationsService service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_member(member_id bigint primary key,status varchar(1),del_flag varchar(1),withdrawable decimal(18,2))",
            "create table fy_operations_config(config_key varchar(80),config_value varchar(80))",
            "create table fy_business_payout(id bigint auto_increment primary key,bill_no varchar(80),member_id bigint,request_id varchar(80),kind varchar(24),trip_id bigint,amount_cents bigint,reason varchar(500),status varchar(24) default 'PENDING',channel_id varchar(80),package_info varchar(1000))",
            "create table fy_wallet_ledger(event_key varchar(120) primary key,member_id bigint,delta_cents bigint,kind varchar(24),business_id bigint)",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_member values(1,'0','0',99.99)");
        db.store.update("insert into fy_operations_config values('withdrawMinimumCents','10000'),('withdrawalEnabled','true')");
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
    }
    long request(long cents,String key){return number(service.requestPayout(1,map("kind","WITHDRAW","amount_cents",cents,"request_id",key,"reason","test")),"id");}
    @Test void oldHundredYuanSettingDoesNotBlockFullSmallBalance(){
        long id=request(9999,"full-balance");assertTrue(id>0);assertEquals(id,request(9999,"full-balance"));
        assertEquals(0,db.store.count("select withdrawable from fy_member where member_id=1"));
        assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger"));
        service.auditPayout(id,false,"test rejected","test");
        assertEquals(9999,db.store.count("select withdrawable*100 from fy_member where member_id=1"));
    }
    @Test void oneCentAcceptedButInvalidAndOverBalanceNeverReserveFunds(){
        request(1,"one-cent-test");
        assertThrows(RuntimeException.class,()->request(0,"zero-test"));
        assertThrows(RuntimeException.class,()->request(10000,"over-balance"));
        assertEquals(9998,db.store.count("select withdrawable*100 from fy_member where member_id=1"));
        assertEquals(1,db.store.count("select count(*) from fy_business_payout"));
    }
    @Test void closedChannelCannotBeAdvertisedAsAvailable(){
        WechatPayChannel channel=mock(WechatPayChannel.class);when(channel.setting(anyString())).thenReturn("");
        OperationsPayments payments=new OperationsPayments(db.store,service,channel,db.manager);
        assertThrows(RuntimeException.class,payments::requireTransfers);
        assertEquals(false,payments.status().get("transfer"));
        assertEquals(0,db.store.count("select count(*) from fy_business_payout"));
    }
}
