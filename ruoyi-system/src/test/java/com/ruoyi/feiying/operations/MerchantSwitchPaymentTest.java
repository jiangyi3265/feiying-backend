package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.exception.ServiceException;

class MerchantSwitchPaymentTest {
    private static final String OLD="1900000011", NEW="1900000022", APP="wx0000000000000001";
    final RegressionDatabase db=new RegressionDatabase();
    final OperationsService business=mock(OperationsService.class);
    final WechatPayChannel original=mock(WechatPayChannel.class), current=mock(WechatPayChannel.class);
    final OperationsPayments payments=new OperationsPayments(db.store,business,original,db.manager);
    final WechatPayMerchants registry=(WechatPayMerchants)ReflectionTestUtils.getField(payments,"merchants");

    @BeforeEach void setup() {
        db.schema("create table fy_member_wechat(app_id varchar(32),member_id bigint,open_id varchar(64))",
            "create table fy_business_payment(id bigint primary key,kind varchar(20),business_id bigint,member_id bigint,payment_no varchar(40),amount_cents bigint,status varchar(20),expires_at timestamp,prepay_id varchar(100),transaction_id varchar(100),wechat_mchid varchar(20))",
            "create table fy_business_refund(id bigint primary key,payment_id bigint,refund_no varchar(40),amount_cents bigint,status varchar(20),reason varchar(40),update_time timestamp,error_message varchar(100))",
            "create table fy_business_payout(id bigint primary key,member_id bigint,status varchar(32),package_info varchar(50),wechat_mchid varchar(20))");
        db.store.update("insert into fy_member_wechat values(?,1,'OPENID')",APP);
        db.store.update("insert into fy_business_payment values(1,'BOOKING',51,1,'PAYOLD',200,'READY',?,'oldprepay',null,null),(2,'BOOKING',52,1,'PAYNEW',200,'UNPAID',?,null,null,null)",now().plusHours(2),now().plusHours(2));
        when(original.merchant()).thenReturn(OLD);when(current.merchant()).thenReturn(NEW);
        when(original.appId()).thenReturn(APP);when(current.appId()).thenReturn(APP);
        ReflectionTestUtils.setField(registry,"additional",current);
        ReflectionTestUtils.setField(registry,"active",current);
    }

    @Test void firstAttemptPinsOwnerEvenOnTimeoutAndRetriesAfterSwitchingDefault() {
        when(current.call(eq("POST"),eq("/v3/pay/transactions/jsapi"),anyMap()))
            .thenThrow(new ServiceException("timeout")).thenReturn(map("prepay_id","newprepay"));
        assertThrows(ServiceException.class,()->payments.prepare(1,"BOOKING",52));
        Map<String,Object> saved=db.store.required("select * from fy_business_payment where id=2");
        assertEquals("CREATING",saved.get("status"));assertEquals(NEW,saved.get("wechat_mchid"));
        ReflectionTestUtils.setField(registry,"active",original);
        when(current.client("newprepay")).thenReturn(map("signedBy",NEW));
        when(original.client("oldprepay")).thenReturn(map("signedBy",OLD));
        assertEquals(NEW,payments.prepare(1,"BOOKING",52).get("signedBy"));
        assertEquals(OLD,payments.prepare(1,"BOOKING",51).get("signedBy"));
        verify(original,never()).call(eq("POST"),anyString(),anyMap());
    }

    @Test void eachRefundQueriesAndSubmitsWithItsOwnMerchant() {
        db.store.update("update fy_business_payment set status='PAID', transaction_id='TEST-WX'");
        db.store.update("update fy_business_payment set wechat_mchid=? where id=2",NEW);
        for(long id=1;id<=2;id++){
            String refundNo="REF"+id,tradeNo=id==1?"PAYOLD":"PAYNEW";
            WechatPayChannel channel=id==1?original:current;
            db.store.update("insert into fy_business_refund(id,payment_id,refund_no,amount_cents,status,reason) values(?,?,?,200,'PENDING','测试')",id,id,refundNo);
            when(channel.call("GET","/v3/refund/domestic/refunds/"+refundNo,null)).thenReturn(map("not_found",true));
            when(channel.call(eq("POST"),eq("/v3/refund/domestic/refunds"),anyMap())).thenReturn(map("out_refund_no",refundNo,"out_trade_no",tradeNo,"refund_id","WX"+id,"status","SUCCESS","amount",map("refund",200,"total",200)));
            payments.refund(id);
            verify(business).refunded(refundNo,"WX"+id,200);
        }
        verify(original,never()).call("GET","/v3/refund/domestic/refunds/REF2",null);
        verify(current,never()).call("GET","/v3/refund/domestic/refunds/REF1",null);
    }

    @Test void callbacksRequireMatchingVerifierMerchantAndOrder() {
        db.store.update("update fy_business_payment set wechat_mchid=? where id=2",NEW);
        when(original.decryptNotification("old")).thenReturn(receipt(OLD,"PAYOLD"));
        when(current.decryptNotification("new")).thenReturn(receipt(NEW,"PAYNEW"));
        when(current.decryptNotification("old-order")).thenReturn(receipt(NEW,"PAYOLD"));
        when(current.decryptNotification("other-merchant")).thenReturn(receipt(OLD,"PAYOLD"));
        payments.acceptNotification(null,"so","t","n","s","old");
        payments.acceptNotification(NEW,"sn","t","n","s","new");
        verify(business).paid("PAYOLD","WXPAYOLD",200);verify(business).paid("PAYNEW","WXPAYNEW",200);
        assertThrows(ServiceException.class,()->payments.acceptNotification(NEW,"sn","t","n","s","old-order"));
        assertThrows(ServiceException.class,()->payments.acceptNotification(NEW,"sn","t","n","s","other-merchant"));
        assertThrows(ServiceException.class,()->payments.acceptNotification("unconfigured","sn","t","n","s","new"));
        doThrow(new ServiceException("invalid")).when(current).verify("wrong","t","n","s","bad-signature");
        assertThrows(ServiceException.class,()->payments.acceptNotification(NEW,"wrong","t","n","s","bad-signature"));
        verify(current,never()).decryptNotification("bad-signature");
        verifyNoMoreInteractions(business);
    }
    private Map<String,Object> receipt(String merchant,String trade){
        return map("mchid",merchant,"appid",APP,"trade_state","SUCCESS","out_trade_no",trade,"transaction_id","WX"+trade,"amount",map("total",200,"currency","CNY"));
    }

    @Test void oldOrderQueriesAndPayoutConfirmationsKeepTheirMerchant() {
        when(original.call("GET","/v3/pay/transactions/out-trade-no/PAYOLD?mchid="+OLD,null)).thenReturn(receipt(OLD,"PAYOLD"));
        payments.query(1,false);verify(business).paid("PAYOLD","WXPAYOLD",200);
        db.store.update("insert into fy_business_payout values(8,1,'WAIT_USER_CONFIRM','original-package',null),(9,1,'WAIT_USER_CONFIRM','new-package',?)",NEW);
        assertEquals(OLD,payments.confirmTransfer(1,8).get("mchId"));assertEquals(NEW,payments.confirmTransfer(1,9).get("mchId"));
        verify(current,never()).call(anyString(),anyString(),any());
    }
}
