package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.time.LocalDateTime;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import com.ruoyi.feiying.service.MemberIdentityService;

class BookingMemberIdentityTest {
    JdbcTemplate jdbc; OperationsService service;
    MemberIdentityService identity=new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32]));
    @BeforeEach void setup() {
        JdbcDataSource source=new JdbcDataSource();source.setURL("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1");
        jdbc=new JdbcTemplate(source);
        jdbc.execute("create table fy_member(member_id bigint primary key,real_name varchar(50),id_card_cipher varchar(500),id_card_last4 varchar(4),birthday varchar(20),identity_consent_time timestamp,update_by varchar(50),update_time timestamp,del_flag varchar(1) default '0')");
        jdbc.update("insert into fy_member(member_id) values(1)");
        service=new OperationsService(new OperationsStore(jdbc),identity);
    }
    Map<String,Object> person(String relation,String name) {
        String first="11010120000101001";int[] weights={7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2};int sum=0;
        for(int i=0;i<17;i++)sum+=(first.charAt(i)-'0')*weights[i];
        Map<String,Object> value=new HashMap<>();value.put("name",name);value.put("id_card",first+"10X98765432".charAt(sum%11));value.put("relation",relation);value.put("consented_at",LocalDateTime.now().toString());return value;
    }
    @Test void ownConsentedBookingMakesEmptyMemberSearchableForInsurance() {
        Map<String,Object> own=person("本人","康测试");service.rememberOwnIdentity(1,Arrays.asList(own,person("子女","家人")));
        assertEquals("康测试",jdbc.queryForObject("select real_name from fy_member where real_name like '%康%'",String.class));
        String cipher=jdbc.queryForObject("select id_card_cipher from fy_member",String.class);
        assertNotEquals(own.get("id_card"),cipher);assertEquals(own.get("id_card"),identity.decrypt(cipher));
        service.rememberOwnIdentity(1,Collections.singletonList(person("本人","其他姓名")));
        assertEquals(cipher,jdbc.queryForObject("select id_card_cipher from fy_member",String.class));
        assertEquals("康测试",jdbc.queryForObject("select real_name from fy_member",String.class));
    }
    @Test void familyAndAmbiguousOrUnconsentedPeopleCannotBecomeAccountOwner() {
        service.rememberOwnIdentity(1,Collections.singletonList(person("子女","康测试")));
        service.rememberOwnIdentity(1,Arrays.asList(person("本人","康测试"),person("本人","另一人")));
        Map<String,Object> noConsent=person("本人","康测试");noConsent.remove("consented_at");
        service.rememberOwnIdentity(1,Collections.singletonList(noConsent));
        assertNull(jdbc.queryForObject("select id_card_cipher from fy_member",String.class));
        jdbc.update("update fy_member set real_name='原姓名'");
        service.rememberOwnIdentity(1,Collections.singletonList(person("本人","康测试")));
        assertNull(jdbc.queryForObject("select id_card_cipher from fy_member",String.class));
        assertEquals("原姓名",jdbc.queryForObject("select real_name from fy_member",String.class));
    }
}
