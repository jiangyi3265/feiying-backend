package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.feiying.service.MemberIdentityService;
import java.util.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.Test;

class BookingChildPriceTest {
    private String identity(String birth,int sequence){
        String first="110101"+birth+String.format("%03d",sequence);
        int[] weights={7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2};int sum=0;
        for(int i=0;i<17;i++)sum+=(first.charAt(i)-'0')*weights[i];
        return first+"10X98765432".charAt(sum%11);
    }
    @Test void bookingAndPaymentUseHighestAdultHalfAndIgnoreClientPrices(){
        for(String mode:Arrays.asList("DRIVE","RIDE")){
            OperationsStore db=mock(OperationsStore.class,invocation->{
                if(invocation.getMethod().getName().equals("one"))return null;
                if(invocation.getMethod().getName().equals("insert"))return 101L;
                return RETURNS_DEFAULTS.answer(invocation);
            });
            MemberIdentityService identity=new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32]));
            OperationsService service=spy(new OperationsService(db,identity));
            Map<String,Object> trip=map("id",1L,"activity_id",103L,"status","OPEN","start_at",LocalDate.now().plusMonths(2)+" 09:00:00","deadline",LocalDate.now().plusMonths(1)+" 09:00:00","drive_cents",2980000L,"ride_cents",2680000L,"capacity",20,"rules_json",json(map("child_age",12,"child_bps",3000)));
            when(db.required("select * from fy_trip where id=? for update",1L)).thenReturn(trip);
            trip.put("contract_text","修改后的协议补充说明");trip.put("contract_file","existing-pdf");
            doReturn(map("id",101L)).when(service).booking(5L,101L);
            List<Map<String,Object>> people=Arrays.asList(map("name","测试成人","id_card",identity("19900101",1),"relation","本人","consent",true),map("name","测试儿童","id_card",identity(LocalDate.now().minusYears(6).format(DateTimeFormatter.BASIC_ISO_DATE),2),"relation","子女","consent",true,"price_cents",1));
            service.createBooking(5L,map("trip_id",1L,"request_id","child-price-test-"+mode,"mode",mode,"vehicle_id",9L,"contact_name","测试联系人","phone","13700000000","people",people,"total_cents",1));
            Object[] insert=mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("insert")).findFirst().orElseThrow().getArguments();
            long expected=("DRIVE".equals(mode)?2980000:2680000)+1490000;
            assertEquals(expected,insert[12]);assertEquals(expected,insert[14]);
            assertEquals("修改后的协议补充说明",insert[19]);
            List<Map<String,Object>> saved=array(identity.decrypt((String)insert[10]));assertEquals(1490000,number(saved.get(1),"price_cents"));
            Object[] payment=mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("update")&&i.<String>getArgument(0).startsWith("insert into fy_business_payment")).findFirst().orElseThrow().getArguments();
            assertEquals(expected,payment[5]);
            Object[] snapshot=mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("update")&&i.<String>getArgument(0).startsWith("update fy_trip_booking set contract_file")).findFirst().orElseThrow().getArguments();
            assertEquals(1490000,number(object((String)snapshot[3]),"child_price_cents"));
            assertEquals("existing-pdf",snapshot[1]);
        }
    }
}
