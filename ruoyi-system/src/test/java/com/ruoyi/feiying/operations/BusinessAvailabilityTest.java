package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.service.MemberIdentityService;
import com.ruoyi.feiying.mapper.ShopMapper;

class BusinessAvailabilityTest {
    RegressionDatabase db; OperationsService service; OperationsAdmin admin;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_operations_config(config_key varchar(80) primary key,config_value varchar(80))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
        admin=db.transactional(new OperationsAdmin(db.store,service));
    }
    @Test void absentSettingsCloseEveryNewTransactionWithoutSideEffects(){
        assertFalse(BusinessAvailability.enabled(db.store,"mallEnabled"));
        assertFalse(BusinessAvailability.enabled(db.store,"withdrawalEnabled"));
        ShopMapper mapper=mock(ShopMapper.class);ShopOperations shop=new ShopOperations(db.store,mapper);
        assertThrows(RuntimeException.class,shop::requireOpen);
        assertThrows(RuntimeException.class,()->shop.quote(1,1));
        assertThrows(RuntimeException.class,()->shop.cart(1,map("product_id",1,"quantity",1)));
        assertThrows(RuntimeException.class,()->service.balancePayment(1,"SHOP",1));
        assertThrows(RuntimeException.class,()->service.requestPayout(1,map("kind","WITHDRAW","amount_cents",1,"request_id","paused-test")));
        verifyNoInteractions(mapper);
    }
    @Test void switchesPersistIndependentlyAndAuditEachChange(){
        admin.save("feature-settings",map("mall_enabled",true,"withdrawal_enabled",false),"admin");
        BusinessAvailability.requireMall(db.store);
        assertThrows(RuntimeException.class,()->BusinessAvailability.requireWithdrawal(db.store));
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",true),"admin");
        assertThrows(RuntimeException.class,()->BusinessAvailability.requireMall(db.store));
        BusinessAvailability.requireWithdrawal(db.store);
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",false),"admin");
        assertEquals(3,db.store.count("select count(*) from fy_operations_audit"));
        assertEquals(2,db.store.count("select count(*) from fy_operations_config"));
    }
    @Test void malformedSettingsRollbackAndNeverEnableAnything(){
        assertThrows(RuntimeException.class,()->admin.save("feature-settings",map("mall_enabled","true"),"admin"));
        assertEquals(0,db.store.count("select count(*) from fy_operations_config"));
    }
    @Test void enablingWithdrawalDoesNotBypassMissingMerchantChannel(){
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",true),"admin");
        WechatPayChannel channel=mock(WechatPayChannel.class);when(channel.setting(anyString())).thenReturn("");
        OperationsPayments payments=new OperationsPayments(db.store,service,channel,db.manager);
        assertEquals(true,payments.status().get("withdrawal"));assertEquals(false,payments.status().get("transfer"));
        assertThrows(RuntimeException.class,payments::requireTransfers);
        assertThrows(RuntimeException.class,()->payments.prepare(1,"SHOP",1));
        verify(channel,never()).ready();
    }
    @Test void contentSwitchesBlockOldPublicLinksButKeepOwnedHistoryAvailable(){
        for(String path:new String[]{"/app/gather","/app/activity/181","/app/operations/trips","/app/operations/trips/103","/app/operations/review-insights","/app/operations/official-shares"})
            assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,path,"GET"),path);
        assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/bookings","POST"));
        assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/payments/BOOKING/8","POST"));
        assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/community/8/image/photo","GET"));
        for(String path:new String[]{"/app/discover","/app/operations/features","/app/operations/bookings/8","/app/operations/my-bookings","/app/signup/8","/app/operations/bookings/8/refund"})
            assertDoesNotThrow(()->BusinessAvailability.requirePublicAccess(db.store,path,"GET"));
        assertDoesNotThrow(()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/bookings/8/refund","POST"));
        assertDoesNotThrow(()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/payments/BOOKING/8/refresh","POST"));
    }
    @Test void contentSwitchesCanReopenIndependentlyWithoutLegacySettingsResettingThem(){
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",false,"activities_enabled",true,"community_enabled",false),"admin");
        assertDoesNotThrow(()->BusinessAvailability.requirePublicAccess(db.store,"/app/activity/181","GET"));
        assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/community","GET"));
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",false,"activities_enabled",false,"community_enabled",true),"admin");
        assertThrows(RuntimeException.class,()->BusinessAvailability.requirePublicAccess(db.store,"/app/activity/181","GET"));
        assertDoesNotThrow(()->BusinessAvailability.requirePublicAccess(db.store,"/app/operations/community","POST"));
        admin.save("feature-settings",map("mall_enabled",true,"withdrawal_enabled",false),"old-admin-client");
        assertFalse(BusinessAvailability.enabled(db.store,"activitiesEnabled"));
        assertTrue(BusinessAvailability.enabled(db.store,"communityEnabled"));
        assertThrows(RuntimeException.class,()->admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",false,"community_enabled","true"),"admin"));
        assertTrue(BusinessAvailability.enabled(db.store,"mallEnabled"));
    }
    @Test void discoverCanCloseAndReopenWithoutChangingOtherServicesOrLegacyClientsResettingIt(){
        db.schema("create table fy_member_plan(enabled boolean)","create table fy_partner_store(enabled boolean)");
        assertEquals(false,service.features().get("discover"));
        admin.save("feature-settings",map("discover_enabled",true,"mall_enabled",false,"withdrawal_enabled",false,"activities_enabled",true,"community_enabled",false),"admin");
        assertEquals(true,service.features().get("discover"));
        admin.save("feature-settings",map("mall_enabled",false,"withdrawal_enabled",false),"old-admin");
        assertEquals(true,service.features().get("discover"));
        assertThrows(RuntimeException.class,()->admin.save("feature-settings",map("discover_enabled","false","mall_enabled",true,"withdrawal_enabled",false),"admin"));
        assertEquals(true,service.features().get("discover"));
        assertEquals(false,service.features().get("mall"));
        admin.save("feature-settings",map("discover_enabled",false,"mall_enabled",false,"withdrawal_enabled",false),"admin");
        assertEquals(false,service.features().get("discover"));
        assertEquals(true,service.features().get("activities"));
        assertEquals(3,db.store.count("select count(*) from fy_operations_audit"));
    }
    @Test void closedDiscoverReturnsEmptyDataWithoutLoadingActivityOrCommunityContent(){
        com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl app=new com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl();
        org.springframework.test.util.ReflectionTestUtils.setField(app,"operationsStore",db.store);
        java.util.Map<String,Object> result=app.discover(null);
        assertNull(result.get("featured"));
        for(String key:new String[]{"activities","content","stories"})assertEquals(java.util.Collections.emptyList(),result.get(key));
        assertEquals(java.util.Collections.emptyMap(),result.get("heat"));
    }
}
