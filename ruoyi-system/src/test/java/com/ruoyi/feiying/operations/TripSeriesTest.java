package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;
import java.util.*;
import org.junit.jupiter.api.*;

class TripSeriesTest {
    RegressionDatabase db; OperationsService service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_activity(activity_id bigint primary key,del_flag varchar(1))",
            "create table fy_trip(id bigint auto_increment primary key,activity_id bigint,leader_id bigint,start_at timestamp,end_at timestamp,deadline timestamp,min_people int,capacity int,drive_cents bigint,ride_cents bigint,manual_allowed boolean,settlement_bps int,advance_limit_cents bigint,review_reward_cents bigint,referral_coupon_cents bigint,referral_cash_cents bigint,coupon_days int,contract_text varchar(100),support_json varchar(100),contract_file varchar(100),rules_json varchar(4000))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_activity values(7,'0')");
        OperationsService target=spy(new OperationsService(db.store,mock(MemberIdentityService.class)));
        doReturn(map()).when(target).requireLeader(anyLong());service=db.transactional(target);
    }
    Map<String,Object> dates(int offset){return map("start_at",now().plusDays(offset),"end_at",now().plusDays(offset+2),"deadline",now().plusDays(offset-2));}
    Map<String,Object> input(){Map<String,Object> b=map("leader_id",10,"min_people",15,"capacity",25,"drive_cents",113000,"ride_cents",169900,"settlement_bps",0,"advance_limit_cents",0,"review_reward_cents",0,"referral_coupon_cents",0,"referral_cash_cents",0,"coupon_days",30,"quota_mode","SHARED","gather_name","山咀港","cancel_enabled",true,"refund_enabled",true,"refund_sla_hours",24,"refund_fee_mode","CALENDAR_DAYS_V1");b.putAll(dates(10));b.put("additional_periods",List.of(dates(17),dates(24)));return b;}
    @Test void createsIndependentTripsWithSamePricesLocationAndRefundRules(){
        Map<String,Object> b=input();service.saveActivityTrip(7,b,"test");
        List<Map<String,Object>> rows=db.store.list("select * from fy_trip order by start_at");assertEquals(3,rows.size());
        for(Map<String,Object> t:rows){assertEquals(113000,number(t,"drive_cents"));assertEquals(169900,number(t,"ride_cents"));assertEquals(15,number(t,"min_people"));assertEquals(25,number(t,"capacity"));assertEquals("山咀港",TripRules.read(t).get("gather_name"));assertEquals("CALENDAR_DAYS_V1",TripRules.read(t).get("refund_fee_mode"));}
        assertEquals(rows.get(0).get("rules_json"),rows.get(2).get("rules_json"));
    }
    @Test void invalidLaterPeriodRollsBackEarlierInsertAndAudit(){
        Map<String,Object> b=input();Map<String,Object> bad=dates(17);bad.put("end_at",now());b.put("additional_periods",List.of(bad));
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));assertEquals(0,db.store.count("select count(*) from fy_trip"));assertEquals(0,db.store.count("select count(*) from fy_operations_audit"));
    }
    @Test void duplicatesAreRejectedWithoutChangingExistingTrip(){
        Map<String,Object> b=input();service.saveActivityTrip(7,b,"test");List<Map<String,Object>> before=db.store.list("select * from fy_trip order by id");
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));assertEquals(before,db.store.list("select * from fy_trip order by id"));
    }
    @Test void batchCannotEditAnExistingTripOrOverridePerPeriodCommercialRules(){
        Map<String,Object> b=input();b.put("id",1);assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));
        Map<String,Object> attempted=input();Map<String,Object> d=dates(17);d.put("drive_cents",1);attempted.put("additional_periods",List.of(d));
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,attempted,"test"));assertEquals(0,db.store.count("select count(*) from fy_trip"));
    }
    @Test void batchLimitAndDuplicateDatesAreValidated(){
        Map<String,Object> b=input();b.put("additional_periods",Collections.nCopies(104,dates(17)));assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));
        b.put("additional_periods",List.of(dates(17),dates(17)));assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));assertEquals(0,db.store.count("select count(*) from fy_trip"));
    }

    @Test void singleDepartureChecksNewAndMovedTripsButExistingDuplicatesCanBeCorrected() {
        db.schema("alter table fy_trip add status varchar(20) default 'OPEN'",
                "alter table fy_trip add version int default 0",
                "create table fy_trip_booking(trip_id bigint)");
        Map<String,Object> first = input();
        first.remove("additional_periods");
        long firstId = number(service.saveActivityTrip(7, first, "test"), "id");
        assertThrows(ServiceException.class, () -> service.saveActivityTrip(7, first, "test"));
        Map<String,Object> later = new LinkedHashMap<>(first);
        later.put("start_at", date(first.get("start_at")).plusHours(1));
        long laterId = number(service.saveActivityTrip(7, later, "test"), "id");
        Map<String,Object> edit = new LinkedHashMap<>(first);
        edit.put("id", laterId);
        edit.put("version", 0);
        assertThrows(ServiceException.class, () -> service.saveActivityTrip(7, edit, "test"));

        // Trips published before duplicate checks still need their end time corrected.
        db.jdbc.update("update fy_trip set start_at=(select start_at from fy_trip where id=?) where id=?", firstId, laterId);
        edit.put("end_at", date(first.get("start_at")).plusHours(6));
        Map<String,Object> saved = service.saveActivityTrip(7, edit, "test");
        assertEquals(laterId, number(saved, "id"));
        assertEquals(2, db.store.count("select count(*) from fy_trip"));
        assertEquals(1, number(saved, "version"));
    }
}
