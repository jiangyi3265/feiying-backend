package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class BookingParticipantsTest {
    JdbcTemplate jdbc;
    BookingParticipants participants;
    final MemberIdentityService identity=new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32]));
    static String id(String first) {
        int[] weights={7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2};int sum=0;
        for(int i=0;i<17;i++)sum+=(first.charAt(i)-'0')*weights[i];
        return first+"10X98765432".charAt(sum%11);
    }
    static final String ADULT=id("11010120000101001"),CHILD=id("11010120200101001"),OTHER=id("11010119900101001");
    Map<String,Object> person(String name,String number,String relation) {
        return map("name",name,"id_card",number,"relation",relation,"consented_at","2026-11-01T10:00:00");
    }
    @BeforeEach void setup() {
        JdbcDataSource source=new JdbcDataSource();source.setURL("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        jdbc=new JdbcTemplate(source);
        jdbc.execute("create table fy_member(member_id bigint primary key,real_name varchar(50),id_card_cipher varchar(500),identity_consent_time timestamp,status varchar(1) default '0',del_flag varchar(1) default '0')");
        jdbc.execute("create table fy_trip_booking(id bigint primary key,member_id bigint,roster_cipher varchar(20000))");
        jdbc.execute("create table fy_signup(signup_id bigint primary key,member_id bigint,companions varchar(20000),del_flag varchar(1) default '0')");
        jdbc.update("insert into fy_member(member_id,real_name,id_card_cipher,identity_consent_time) values(1,'本人测试',?,CURRENT_TIMESTAMP)",identity.encrypt(ADULT));
        jdbc.update("insert into fy_member(member_id) values(2)");
        booking(10,1,person("本人旧姓名",ADULT,"本人"),person("儿童测试",CHILD,"子女"));
        booking(20,1,person("儿童新姓名",CHILD,"子女"));
        booking(30,2,person("他人测试",OTHER,"朋友"));
        participants=new BookingParticipants(new OperationsStore(jdbc),identity);
    }
    @SafeVarargs final void booking(long booking,long member,Map<String,Object>... people) {
        jdbc.update("insert into fy_trip_booking values(?,?,?)",booking,member,identity.encrypt(json(Arrays.asList(people))));
    }
    Map<String,Object> selection(String ref) { return map("participant_ref",ref,"consent",true); }
    @Test void listsOnlyOwnConsentedIdentitiesWithSelfFirstAndLatestDeduplicated() {
        Map<String,Object> noConsent=person("未确认",OTHER,"朋友");noConsent.remove("consented_at");booking(40,1,noConsent);
        List<Map<String,Object>> choices=participants.list(1);
        assertEquals(2,choices.size());assertEquals("本人测试",choices.get(0).get("name"));assertEquals(true,choices.get(0).get("is_self"));
        assertEquals("儿童新姓名",choices.get(1).get("name"));assertEquals("2020-01-01",choices.get(1).get("birthday"));
        String output=json(choices);for(String raw:Arrays.asList(ADULT,CHILD,OTHER))assertFalse(output.contains(raw));
        assertFalse(output.contains("id_card_cipher"));assertFalse(output.contains("他人测试"));
        assertEquals("**************"+CHILD.substring(14),choices.get(1).get("id_card_masked"));
    }
    @Test void savedChoicesResolveOnServerIgnoringForgedNameAndNumber() {
        for(Map<String,Object> choice:participants.list(1)) {
            Map<String,Object> input=selection(text(choice,"ref"));input.put("name","伪造姓名");input.put("id_card",OTHER);
            Map<String,Object> resolved=participants.resolve(1,Arrays.asList(input)).get(0);
            assertEquals(choice.get("name"),resolved.get("name"));assertEquals(flag(choice,"is_self")?ADULT:CHILD,resolved.get("id_card"));
            assertFalse(resolved.containsKey("participant_ref"));assertEquals(true,resolved.get("consent"));
        }
    }
    @Test void rejectsAnotherAccountsReferencesEvenWithRealFingerprint() {
        for(Map<String,Object> choice:participants.list(1))
            assertThrows(ServiceException.class,()->participants.resolve(2,Arrays.asList(selection(text(choice,"ref")))));
    }
    @Test void changesToProfileOrPreviousRosterRequireReselection() {
        List<Map<String,Object>> choices=participants.list(1);
        jdbc.update("update fy_member set real_name='更新姓名' where member_id=1");
        jdbc.update("update fy_trip_booking set roster_cipher=? where id=20",identity.encrypt(json(Arrays.asList(person("更改姓名",CHILD,"子女")))));
        for(Map<String,Object> choice:choices)
            assertThrows(ServiceException.class,()->participants.resolve(1,Arrays.asList(selection(text(choice,"ref")))));
    }
    @Test void selectionRequiresFreshConsentAndDoesNotReuseOldConsentTime() {
        Map<String,Object> input=selection(text(participants.list(1).get(1),"ref"));input.put("consent",false);
        assertThrows(ServiceException.class,()->participants.resolve(1,Arrays.asList(input)));
        input.put("consent",true);
        assertFalse(participants.resolve(1,Arrays.asList(input)).get(0).containsKey("consented_at"));
    }
    @Test void oldManualRequestsRemainCompatible() {
        Map<String,Object> manual=map("name","手填测试","id_card",OTHER,"relation","朋友","consent",true);
        assertEquals(manual,participants.resolve(1,Arrays.asList(manual)).get(0));
        assertThrows(ServiceException.class,()->participants.resolve(1,Collections.emptyList()));
        assertThrows(ServiceException.class,()->participants.resolve(1,Collections.nCopies(9,manual)));
    }
    @Test void legacyCompanionsAreReusableButIncompleteRowsAreSkippedAndOwnershipChecked() {
        Map<String,Object> legacy=map("name","旧版同行人","relation","配偶","idCardCipher",identity.encrypt(OTHER),"identityConsentTime",1L);
        jdbc.update("insert into fy_signup(signup_id,member_id,companions) values(50,1,?)",json(Arrays.asList(legacy,map("name","旧版未填证件","relation","朋友"))));
        Map<String,Object> choice=participants.list(1).get(2);assertTrue(text(choice,"ref").startsWith("SIGNUP:50:0:"));
        assertEquals(OTHER,participants.resolve(1,Arrays.asList(selection(text(choice,"ref")))).get(0).get("id_card"));
        assertThrows(ServiceException.class,()->participants.resolve(2,Arrays.asList(selection(text(choice,"ref")))));
        jdbc.update("update fy_signup set del_flag='2' where signup_id=50");
        assertEquals(2,participants.list(1).size());
        assertThrows(ServiceException.class,()->participants.resolve(1,Arrays.asList(selection(text(choice,"ref")))));
        jdbc.update("update fy_signup set del_flag='0' where signup_id=50");
        jdbc.update("update fy_signup set companions='[]' where signup_id=50");
        assertThrows(ServiceException.class,()->participants.resolve(1,Arrays.asList(selection(text(choice,"ref")))));
    }
    @Test void incompleteSelfDoesNotBlockManualEnrollmentAndBadReferencesFailClosed() {
        assertEquals(1,participants.list(2).size());
        for(String ref:Arrays.asList("BOOKING:30:0:invalid","BOOKING:30:8:012345678901234567890123","SELF:bad","SIGNUP:-1:0:012345678901234567890123"))
            assertThrows(ServiceException.class,()->participants.resolve(1,Arrays.asList(selection(ref))));
    }
    @Test void bookingWithSavedPeopleRechecksDuplicatesAndCalculatesPriceFromActualIdentity() {
        OperationsStore db=mock(OperationsStore.class,invocation->{if(invocation.getMethod().getName().equals("one"))return null;return invocation.getMethod().getName().equals("insert")?101L:RETURNS_DEFAULTS.answer(invocation);});
        OperationsService service=spy(new OperationsService(db,identity));
        Map<String,Object> trip=map("id",1L,"activity_id",1L,"status","OPEN","start_at","2027-01-02 08:00:00","deadline","2027-01-01 23:00:00","capacity",20,"drive_cents",10000,"ride_cents",20000,"rules_json",json(map("child_age",12)));
        when(db.required("select * from fy_trip where id=? for update",1L)).thenReturn(trip);
        OperationsStore real=new OperationsStore(jdbc);
        when(db.required("select real_name,id_card_cipher,identity_consent_time from fy_member where member_id=? and status='0' and del_flag='0'",1L))
            .thenReturn(real.required("select real_name,id_card_cipher,identity_consent_time from fy_member where member_id=1"));
        when(db.required("select roster_cipher from fy_trip_booking where id=? and member_id=?",20L,1L))
            .thenReturn(real.required("select roster_cipher from fy_trip_booking where id=20"));
        doReturn(map("id",101L)).when(service).booking(1L,101L);
        List<Map<String,Object>> choices=participants.list(1);
        Map<String,Object> self=selection(text(choices.get(0),"ref")),child=selection(text(choices.get(1),"ref"));
        child.put("birthday","1900-01-01");child.put("price_cents",1);child.put("id_card",OTHER);
        Map<String,Object> input=map("trip_id",1L,"request_id","saved-participants-test","mode","RIDE","contact_name","测试联系人","phone","13800000000","people",Arrays.asList(self,child),"total_cents",1);
        service.createBooking(1L,input);
        Object[] inserted=mockingDetails(db).getInvocations().stream().filter(i->i.getMethod().getName().equals("insert")).findFirst().orElseThrow().getArguments();
        assertEquals(30000L,inserted[12]);assertEquals(30000L,inserted[14]);
        List<Map<String,Object>> roster=array(identity.decrypt((String)inserted[10]));
        assertEquals(ADULT,roster.get(0).get("id_card"));assertEquals(CHILD,roster.get(1).get("id_card"));
        assertEquals("2020-01-01",roster.get(1).get("birthday"));assertEquals(10000L,number(roster.get(1),"price_cents"));
        assertNotEquals("2026-11-01T10:00:00",roster.get(1).get("consented_at"));
        input.put("people",Arrays.asList(self,self));
        assertEquals("参加人身份证不能重复",assertThrows(ServiceException.class,()->service.createBooking(1L,input)).getMessage());
    }
}
