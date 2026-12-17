package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class TripFormationTest {
    private final OperationsStore db=mock(OperationsStore.class);
    private final OperationsService service=new OperationsService(db,mock(MemberIdentityService.class));
    private void trip(boolean manual,long paid){
        when(db.required("select * from fy_trip where id=? for update",11L)).thenReturn(map("id",11L,"status","OPEN","min_people",10,"capacity",20,"manual_allowed",manual,"leader_id",8L));
        when(db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and status='PAID'",11L)).thenReturn(paid);
    }
    @Test void belowMinimumDoesNotAutomaticallyForm(){
        trip(true,9);service.form(11L,null,"",false);
        assertFalse(mockingDetails(db).getInvocations().stream().anyMatch(i->i.getMethod().getName().equals("update")));
    }
    @Test void exactMinimumAutomaticallyFormsBeforeCapacity(){
        trip(false,10);service.form(11L,null,"",false);
        verify(db).update("update fy_trip set status='FORMED',formed_at=now(),formed_by=?,version=version+1 where id=?","automatic",11L);
    }
    @Test void manualFormationNeedsAuthorizationPaidPeopleAndReason(){
        trip(false,1);assertThrows(ServiceException.class,()->service.form(11L,8L,"安排提前出发",true));
        trip(true,0);assertThrows(ServiceException.class,()->service.form(11L,8L,"安排提前出发",true));
        trip(true,1);assertThrows(ServiceException.class,()->service.form(11L,8L,"",true));
        assertDoesNotThrow(()->service.form(11L,8L,"安排提前出发",true));
        verify(db).update("update fy_trip set status='FORMED',formed_at=now(),formed_by=?,version=version+1 where id=?","leader:8",11L);
    }
    @Test void anotherLeaderCannotManuallyFormTrip(){
        trip(true,5);assertThrows(ServiceException.class,()->service.form(11L,9L,"安排提前出发",true));
    }
}
