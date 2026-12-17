package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class TripBookingQuotaTest {
    private final OperationsStore db=mock(OperationsStore.class, invocation -> invocation.getMethod().getName().equals("insert") ? 99L : RETURNS_DEFAULTS.answer(invocation));
    private final MemberIdentityService identity=mock(MemberIdentityService.class);
    private final OperationsService service=spy(new OperationsService(db,identity));
    private Map<String,Object> trip(){return map("id",11L,"activity_id",1L,"status","OPEN","deadline","2099-01-01 08:00:00","start_at","2099-01-02 08:00:00","capacity",8,"drive_cents",10000,"ride_cents",25000,"rules_json",json(map("quota_mode","SPLIT","drive_capacity",6,"ride_capacity",2)));}
    private Map<String,Object> person(){return map("name","测试人员","id_card","11010519491231002X","relation","本人","consent",true);}
    private Map<String,Object> input(String mode){return map("trip_id",11L,"request_id","test-request-001","mode",mode,"vehicle_id",5L,"contact_name","测试人员","phone","13800000000","people",Arrays.asList(person()));}
    private void prepare(){when(db.one("select * from fy_trip_booking where member_id=? and request_id=?",9L,"test-request-001")).thenReturn(null);when(db.one("select id from fy_trip_booking where active_key=?","9:11:RIDE")).thenReturn(null);when(db.one("select id from fy_trip_booking where active_key=?","9:11:5")).thenReturn(null);when(db.required("select * from fy_trip where id=? for update",11L)).thenReturn(trip());doReturn(map("id",99L)).when(service).booking(9L,99L);}
    @Test void createRejectsFullRideEvenWhenDriveHasRoom(){
        prepare();when(db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and mode=? and status in ('UNPAID','PAID','COMPLETED')",11L,"RIDE")).thenReturn(2L);
        ServiceException e=assertThrows(ServiceException.class,()->service.createBooking(9L,input("RIDE")));
        assertEquals("拼车剩余名额不足",e.getMessage());
        assertTrue(mockingDetails(db).getInvocations().stream().noneMatch(i->i.getMethod().getName().equals("insert")));
    }
    @Test void createUsesSelectedModePriceAndRequiresOnlyDriveVehicle(){
        for(String mode:Arrays.asList("DRIVE","RIDE")){
            reset(db);prepare();
            service.createBooking(9L,input(mode));
            org.mockito.invocation.Invocation insertion=mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("insert")).findFirst().get();
            Object[] args=(Object[])insertion.getRawArguments()[1];
            assertEquals(mode,args[5]);assertEquals("DRIVE".equals(mode)?10000L:25000L,args[10]);
            assertEquals("DRIVE".equals(mode)?5L:null,args[4]);assertEquals(1,args[8]);
            List<org.mockito.invocation.Invocation> calls=new ArrayList<>(mockingDetails(db).getInvocations());
            assertEquals("select * from fy_trip where id=? for update",calls.get(0).getArgument(0));
        }
    }
    @Test void editEnforcesModeQuotaExcludingItsOwnBooking(){
        prepare();when(db.required("select trip_id from fy_trip_booking where id=? and member_id=?",99L,9L)).thenReturn(map("trip_id",11L));
        when(db.required("select * from fy_trip_booking where id=? and member_id=? for update",99L,9L)).thenReturn(map("status","UNPAID","expires_at","2099-01-01 00:00:00","version",0,"roster_cipher","saved","mode","RIDE","unit_cents",25000));
        when(db.required("select * from fy_business_payment where kind='BOOKING' and business_id=? for update",99L)).thenReturn(map("id",4L,"status","UNPAID"));
        when(identity.decrypt("saved")).thenReturn("[]");
        String query="select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and id<>? and mode=? and status in ('UNPAID','PAID','COMPLETED')";
        when(db.count(query,11L,99L,"RIDE")).thenReturn(2L);
        Map<String,Object> b=input("RIDE");b.put("version",0);
        assertEquals("拼车剩余名额不足",assertThrows(ServiceException.class,()->service.editBooking(9L,99L,b)).getMessage());
        when(db.count(query,11L,99L,"RIDE")).thenReturn(1L);
        assertDoesNotThrow(()->service.editBooking(9L,99L,b));
    }
    @Test void activityEditorCannotReassignAnotherActivitysTrip(){
        prepare();assertThrows(ServiceException.class,()->service.saveActivityTrip(2L,map("id",11L),"test"));
        verify(service,never()).saveTrip(anyMap(),anyString());
    }
    @Test void onlySharingTheBookedActivityCanEarnAReferral() {
        for (long candidate : Arrays.asList(6L,7L,8L,9L)) {
            reset(db);
            prepare();
            Map<String,Object> booking = input("RIDE");
            booking.put("referrer_id",candidate);
            String activityVisit = "select count(*) from fy_share_visit where referrer_id=? and visitor_id=? and activity_id=?";
            when(db.count(activityVisit,6L,9L,1L)).thenReturn(1L);
            when(db.count(activityVisit,7L,9L,2L)).thenReturn(1L);
            when(db.count(startsWith("select count(*) from fy_invite_visit"),eq(8L),eq(9L),any())).thenReturn(1L);
            when(db.count(activityVisit,9L,9L,1L)).thenReturn(1L);
            service.createBooking(9L,booking);
            org.mockito.invocation.Invocation insert = mockingDetails(db).getInvocations().stream()
                    .filter(i->i.getMethod().getName().equals("insert") && i.<String>getArgument(0).startsWith("insert into fy_trip_booking"))
                    .findFirst().orElseThrow();
            Object[] values = (Object[])insert.getRawArguments()[1];
            assertEquals(candidate == 6L ? Long.valueOf(6) : null,values[15]);
        }
    }
}
