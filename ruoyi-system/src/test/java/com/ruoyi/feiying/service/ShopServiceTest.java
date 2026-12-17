package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.ShopMapper;

/** Isolated state-machine tests, NOT proof of any real provider payment. */
class ShopServiceTest {
    private ShopService service;
    private ShopMapper shop;
    private Map<String,Object> order;
    @BeforeEach void setup() throws Exception {
        service=new ShopService(); shop=mock(ShopMapper.class);
        FyMemberMapper members=mock(FyMemberMapper.class);
        Field f=ShopService.class.getDeclaredField("shop"); f.setAccessible(true); f.set(service,shop);
        f=ShopService.class.getDeclaredField("members");f.setAccessible(true);f.set(service,members);
        com.ruoyi.feiying.operations.OperationsStore db=mock(com.ruoyi.feiying.operations.OperationsStore.class);
        f=ShopService.class.getDeclaredField("commerce");f.setAccessible(true);f.set(service,new com.ruoyi.feiying.operations.ShopOperations(db,shop));
        f=ShopService.class.getDeclaredField("operations");f.setAccessible(true);f.set(service,db);
        FyMember member=new FyMember(); member.setStatus("0");when(members.selectFyMemberByMemberId(7L)).thenReturn(member);
        order=new HashMap<>(); order.put("orderId",1L);order.put("memberId",7L);order.put("productId",2L);
        order.put("quantity",2);order.put("totalCents",2468L);order.put("status","UNPAID");
        when(shop.lock(1L)).thenReturn(order);when(shop.get(1L)).thenReturn(order);when(shop.lockByNo("TEST")).thenReturn(order);
        when(shop.refund(1L)).thenReturn(null);
    }
    @Test void exactMoney() {assertEquals(1234,ShopService.cents(new BigDecimal("12.34")));}
    @Test void invalidMoney() {for(String x:new String[]{"0","-1","0.001","21474836.48"})assertThrows(ServiceException.class,()->ShopService.cents(new BigDecimal(x)));assertThrows(ServiceException.class,()->ShopService.cents(null));}
    @Test void wrongOwner() {assertThrows(ServiceException.class,()->service.detail(1L,8L));}
    @Test void wrongPaymentAmount() {assertThrows(ServiceException.class,()->service.recordPayment("TEST","txn",2467));verify(shop,never()).sell(anyLong(),anyInt());}
    @Test void paidOnceDeductsStock() {when(shop.sell(2L,2)).thenReturn(1);service.recordPayment("TEST","txn",2468);verify(shop).paid(1L,"txn");verify(shop).sell(2L,2);}
    @Test void duplicatePaymentDoesNotSellAgain() {order.put("transactionId","txn");order.put("status","PAID");service.recordPayment("TEST","txn",2468);verify(shop,never()).sell(anyLong(),anyInt());}
    @Test void conflictingPaymentRejected() {order.put("transactionId","first");assertThrows(ServiceException.class,()->service.recordPayment("TEST","other",2468));}
    @Test void cancelledOrderCannotBePaid() {order.put("status","CANCELLED");assertThrows(ServiceException.class,()->service.recordPayment("TEST","txn",2468));}
    @Test void inconsistentStockRejectsPayment() {assertThrows(ServiceException.class,()->service.recordPayment("TEST","txn",2468));verify(shop,never()).paid(anyLong(),anyString());}
    @Test void unpaidCannotShipOrReceive() {assertThrows(ServiceException.class,()->service.ship(1L,"carrier","tracking","admin"));assertThrows(ServiceException.class,()->service.complete(1L,7L));}
    @Test void paidCanShip() {order.put("status","PAID");service.ship(1L,"carrier","tracking","admin");verify(shop).ship(1L,"carrier","tracking");}
    @Test void duplicateShipmentMustMatch() {order.put("status","SHIPPED");order.put("carrier","carrier");order.put("trackingNo","tracking");service.ship(1L,"carrier","tracking","admin");verify(shop,never()).ship(anyLong(),anyString(),anyString());assertThrows(ServiceException.class,()->service.ship(1L,"carrier","changed","admin"));}
    @Test void receiptIsTerminal() {order.put("status","SHIPPED");service.complete(1L,7L);verify(shop).complete(1L);order.put("status","COMPLETED");service.complete(1L,7L);verify(shop,times(1)).complete(1L);assertThrows(ServiceException.class,()->service.cancel(1L,7L));}
    @Test void duplicateCancellationDoesNotRelease() {order.put("status","CANCELLED");service.cancel(1L,7L);verify(shop,never()).release(anyLong(),anyInt());}
    @Test void refundBeforeShipmentOnly() {assertThrows(ServiceException.class,()->service.refund(1L,7L,"reason"));order.put("status","SHIPPED");assertThrows(ServiceException.class,()->service.refund(1L,7L,"reason"));}
    @Test void paidRefundRequestHasOneStableRecord() {order.put("status","PAID");service.refund(1L,7L,"reason");verify(shop).refundCreate(anyString(),eq(1L),eq(7L),eq(2468L),eq("reason"));Map<String,Object> prior=new HashMap<>();prior.put("refundNo","refund-1");when(shop.refund(1L)).thenReturn(prior);assertSame(prior,service.refund(1L,7L,"reason"));verify(shop,times(1)).refundCreate(anyString(),anyLong(),anyLong(),anyLong(),anyString());}
    @Test void paginationAndStatusValidation() {assertThrows(ServiceException.class,()->service.list(7L,"invalid",1,20));assertThrows(ServiceException.class,()->service.list(7L,null,0,20));assertThrows(ServiceException.class,()->service.list(7L,null,1,101));}
}
