package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import com.ruoyi.common.exception.ServiceException;

class OperationsPaymentTest {
    OperationsStore db;OperationsService service;WechatPayChannel channel;OperationsPayments payments;
    @BeforeEach void setup(){db=mock(OperationsStore.class);service=mock(OperationsService.class);channel=mock(WechatPayChannel.class);PlatformTransactionManager manager=mock(PlatformTransactionManager.class);when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());payments=new OperationsPayments(db,service,channel,manager);}
    private Map<String,Object> refund(){when(db.required("select payment_id from fy_business_refund where id=?",1L)).thenReturn(map("payment_id",2L));Map<String,Object> refund=map("id",1L,"refund_no","RF1","payment_id",2L,"amount_cents",1599L,"status","PENDING","reason","未成团");when(db.required("select * from fy_business_refund where id=? for update",1L)).thenReturn(refund);when(db.required("select * from fy_business_payment where id=?",2L)).thenReturn(map("id",2L,"payment_no","PAY1","amount_cents",1599L,"transaction_id","WX_REAL_TRANSACTION"));return refund;}
    @Test void retryQueriesOriginalRefundBeforeAnyNewRequest(){refund();when(channel.call("GET","/v3/refund/domestic/refunds/RF1",null)).thenReturn(map("out_refund_no","RF1","out_trade_no","PAY1","refund_id","CHANNEL1","status","SUCCESS","amount",map("refund",1599L,"total",1599L)));payments.refund(1L);verify(channel,never()).call(eq("POST"),anyString(),any());verify(service).refunded("RF1","CHANNEL1",1599L);}
    @Test void acceptedRefundIsNotMarkedSuccessful(){refund();when(channel.call("GET","/v3/refund/domestic/refunds/RF1",null)).thenReturn(map("not_found",true));when(channel.call(eq("POST"),eq("/v3/refund/domestic/refunds"),any())).thenReturn(map("out_refund_no","RF1","out_trade_no","PAY1","refund_id","CHANNEL1","status","PROCESSING","amount",map("refund",1599L,"total",1599L)));payments.refund(1L);verify(service,never()).refunded(anyString(),anyString(),anyLong());ArgumentCaptor<Map> body=ArgumentCaptor.forClass(Map.class);verify(channel).call(eq("POST"),eq("/v3/refund/domestic/refunds"),body.capture());assertEquals("RF1",body.getValue().get("out_refund_no"));assertEquals("PAY1",body.getValue().get("out_trade_no"));}
    @Test void wrongRefundAmountCannotReleaseCouponOrMarkRefunded(){refund();when(channel.call("GET","/v3/refund/domestic/refunds/RF1",null)).thenReturn(map("out_refund_no","RF1","out_trade_no","PAY1","refund_id","CHANNEL1","status","SUCCESS","amount",map("refund",1598L,"total",1599L)));assertThrows(ServiceException.class,()->payments.refund(1L));verify(service,never()).refunded(anyString(),anyString(),anyLong());}
    @Test void uncertainPaymentMustCloseChannelBeforeLocalCancellation(){Map<String,Object> p=map("id",2L,"payment_no","PAY1","status","CREATING");when(db.required("select * from fy_business_payment where id=? for update",2L)).thenReturn(p);when(channel.merchant()).thenReturn("MERCHANT");when(channel.call("GET","/v3/pay/transactions/out-trade-no/PAY1?mchid=MERCHANT",null)).thenReturn(map("trade_state","NOTPAY"));when(channel.call(eq("POST"),anyString(),any())).thenThrow(new ServiceException("网络结果未确认"));assertThrows(ServiceException.class,()->payments.query(2L,true));verify(service,never()).cancelClosedPayment(anyLong());}
    @Test void quoteNeverStacksCouponAndMembership(){assertEquals(27000,quote(10000,3,9000,0));assertEquals(29500,quote(10000,3,9000,500));assertEquals(0,quote(100,1,9000,500));assertThrows(ServiceException.class,()->quote(100,9,10000,0));assertThrows(ServiceException.class,()->quote(-1,1,10000,0));}
    @Test void generatedMerchantNumbersFitWechatLimit(){assertEquals(32,no("FY").length());assertTrue(no("RF").matches("[A-Za-z0-9]{32}"));}
    @Test void balanceRefundNeverCallsWechat(){refund();when(db.required("select * from fy_business_payment where id=?",2L)).thenReturn(map("id",2L,"transaction_id","BAL_2"));payments.refund(1L);verify(service).balanceRefund(1L);verifyNoInteractions(channel);}
    @Test void queryCannotApplyDifferentMerchantOrder(){when(db.required("select * from fy_business_payment where id=? for update",2L)).thenReturn(map("id",2L,"payment_no","PAY1","status","READY"));when(channel.merchant()).thenReturn("MERCHANT");when(channel.call("GET","/v3/pay/transactions/out-trade-no/PAY1?mchid=MERCHANT",null)).thenReturn(map("trade_state","SUCCESS","out_trade_no","OTHER"));assertThrows(ServiceException.class,()->payments.query(2L,false));verifyNoInteractions(service);}
    @Test void confirmedTransferStillRequiresUserAcceptance(){when(channel.setting("FEIYING_TRANSFER_ENABLED")).thenReturn("true");when(channel.appId()).thenReturn("APP");when(db.required("select * from fy_business_payout where id=? for update",1L)).thenReturn(map("id",1L,"member_id",9L,"bill_no","BILL1","status","PROCESSING","amount_cents",500L));when(db.required("select open_id from fy_member_wechat where app_id=? and member_id=?","APP",9L)).thenReturn(map("open_id","OPEN"));when(channel.call("GET","/v3/fund-app/mch-transfer/transfer-bills/out-bill-no/BILL1",null)).thenReturn(map("out_bill_no","BILL1","state","WAIT_USER_CONFIRM","transfer_bill_no","CHANNEL","package_info","PACKAGE","transfer_amount",500L,"openid","OPEN"));payments.transfer(1L);verify(service).payoutResult("BILL1","WAIT_USER_CONFIRM","CHANNEL","PACKAGE");verify(channel,never()).call(eq("POST"),anyString(),any());}
    @Test void disabledTransferOrMissingSceneCannotAcceptNewRequests(){
        when(db.one("select config_value from fy_operations_config where config_key=?","withdrawalEnabled")).thenReturn(map("config_value","true"));
        when(channel.setting("FEIYING_TRANSFER_ENABLED")).thenReturn("false");
        assertThrows(ServiceException.class,()->payments.requireTransfers());
        when(channel.setting("FEIYING_TRANSFER_ENABLED")).thenReturn("true");
        when(channel.setting("FEIYING_TRANSFER_SCENE_ID")).thenReturn("");
        assertThrows(ServiceException.class,()->payments.requireTransfers());
        assertEquals(false,payments.status().get("transfer"));
        when(channel.setting("FEIYING_TRANSFER_SCENE_ID")).thenReturn("1000");
        payments.requireTransfers();assertEquals(true,payments.status().get("transfer"));
        verifyNoInteractions(service);
    }
}
