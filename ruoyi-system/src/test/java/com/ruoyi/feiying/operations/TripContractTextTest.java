package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;
import java.util.Map;
import org.junit.jupiter.api.*;

class TripContractTextTest {
    RegressionDatabase db; OperationsService service;
    @BeforeEach void setup(){
        db=new RegressionDatabase(); db.schema(
            "create table fy_activity(activity_id bigint primary key,del_flag varchar(1))",
            "create table fy_trip(id bigint primary key,activity_id bigint,status varchar(24),version int,contract_text varchar(20000),contract_file varchar(80),drive_cents bigint,ride_cents bigint,capacity int,rules_json varchar(2000))",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,status varchar(24),contract_snapshot varchar(20000),contract_file varchar(80),contract_hash varchar(80),acknowledged_at varchar(80),total_cents bigint)",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_activity values(7,'0'),(8,'0')");
        db.store.update("insert into fy_trip values(9,7,'OPEN',3,'原说明','pdf-1',2980000,2680000,25,'{}')");
        db.store.update("insert into fy_trip_booking values(1,9,'PAID','原说明','pdf-1','original-hash','2026-10-20',4170000),(2,9,'UNPAID','原说明','pdf-1','original-hash',null,4170000)");
        service=db.transactional(new OperationsService(db.store,mock(MemberIdentityService.class)));
    }
    Map<String,Object> input(){return map("id",9L,"version",3,"update_scope","CONTRACT_TEXT","contract_text","新说明\n请仔细阅读合同。");}
    @Test void locationEditOnBookedTripsUpdatesOnlyNavigationAndChecksTheVersion() {
        Map<String,Object> location=map("id",9L,"version",3,"update_scope","GATHER_LOCATION","gather_name","酒店东门",
            "gather_address","入口","gather_lat",42.569496,"gather_lng",117.234514);
        for(String status:new String[]{"OPEN","FORMED"}) {
            db.store.update("update fy_trip set status=?,version=3,rules_json=? where id=9",status,"{\"refund_fee_bps\":2500}");
            Map<String,Object> before=db.store.required("select * from fy_trip where id=9");
            java.util.List<Map<String,Object>> bookings=db.store.list("select * from fy_trip_booking order by id");
            Map<String,Object> after=service.saveActivityTrip(7,location,"test");
            assertEquals(4,number(after,"version"));
            Map<String,Object> rules=TripRules.read(after);
            assertEquals("酒店东门",rules.get("gather_name")); assertEquals(42.569496,rules.get("gather_lat"));
            assertEquals(2500,number(rules,"refund_fee_bps"));
            before.remove("rules_json");after.remove("rules_json");before.remove("version");after.remove("version");
            assertEquals(before,after); assertEquals(bookings,db.store.list("select * from fy_trip_booking order by id"));
            assertThrows(ServiceException.class,()->service.saveActivityTrip(7,location,"test"));
        }
        location.put("version",4);location.put("drive_cents",1);
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,location,"test"));
        location.remove("drive_cents");location.put("gather_lat",120);
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,location,"test"));
        location.put("gather_lat",42);db.store.update("update fy_trip set status='COMPLETED' where id=9");
        assertThrows(ServiceException.class,()->service.saveActivityTrip(7,location,"test"));
    }
    @Test void bookedAndFormedTripsCanUpdateTextWithoutChangingExistingOrdersOrOtherSettings(){
        for(String state:new String[]{"OPEN","FORMED"}){
            db.store.update("update fy_trip set status=?,version=3 where id=9",state);
            Map<String,Object> before=db.store.required("select * from fy_trip where id=9");
            java.util.List<Map<String,Object>> bookings=db.store.list("select * from fy_trip_booking order by id");
            Map<String,Object> updated=service.saveActivityTrip(7,input(),"test");
            assertEquals(input().get("contract_text"),updated.get("contract_text"));assertEquals(4,number(updated,"version"));
            before.remove("contract_text");before.remove("version");updated.remove("contract_text");updated.remove("version");
            assertEquals(before,updated);assertEquals(bookings,db.store.list("select * from fy_trip_booking order by id"));
        }
    }
    @Test void staleVersionAndWrongActivityAreRejected(){
        Map<String,Object> b=input();b.put("version",2);assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));
        assertThrows(ServiceException.class,()->service.saveActivityTrip(8,input(),"test"));
        assertEquals("原说明",db.store.required("select * from fy_trip where id=9").get("contract_text"));
    }
    @Test void contractTextPathCannotChangePricesPdfOrRules(){
        for(String field:new String[]{"drive_cents","contract_file","rules_json","activity_id"}){
            Map<String,Object> b=input();b.put(field,"unexpected");assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));
        }
        assertEquals(3,db.store.count("select version from fy_trip where id=9"));
    }
    @Test void endedAndCancelledTripsRemainLocked(){
        for(String state:new String[]{"COMPLETED","CANCELLED","SETTLED"}){
            db.store.update("update fy_trip set status=? where id=9",state);
            assertThrows(ServiceException.class,()->service.saveActivityTrip(7,input(),"test"));
        }
    }
    @Test void textLimitAndEmptyTextAreHandled(){
        Map<String,Object> b=input();b.put("contract_text","文".repeat(20001));assertThrows(ServiceException.class,()->service.saveActivityTrip(7,b,"test"));
        b.put("contract_text","");assertEquals("",service.saveActivityTrip(7,b,"test").get("contract_text"));
    }
}
