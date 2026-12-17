package com.ruoyi.feiying.service;

import java.time.LocalDate;
import java.util.Base64;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemberIdentityServiceTest
{
    @Test void newMembersRequireNameIdentityAndSeparateConsent() {
        MemberIdentityService svc = service();
        assertEquals(428, assertThrows(ServiceException.class, () -> svc.prepareNew(new FyMember())).getCode());
        FyMember noNumber = input(); noNumber.setIdCard("  ");
        assertEquals(428, assertThrows(ServiceException.class, () -> svc.prepareNew(noNumber)).getCode());
        FyMember noName = input(); noName.setRealName("  ");
        assertEquals(428, assertThrows(ServiceException.class, () -> svc.prepareNew(noName)).getCode());
        FyMember noConsent = input(); noConsent.setIdentityConfirmed(false);
        assertThrows(ServiceException.class, () -> svc.prepareNew(noConsent));
        FyMember complete = input(); svc.prepareNew(complete);
        assertEquals(sample(), svc.decrypt(complete.getIdCardCipher()));
        assertNull(complete.getIdCard()); assertNotNull(complete.getIdentityConsentTime());
    }
    @Test void memberMapperIsValid() throws Exception {
        org.apache.ibatis.session.Configuration config = new org.apache.ibatis.session.Configuration();
        config.getTypeAliasRegistry().registerAlias("FyMember", FyMember.class);
        try (java.io.InputStream xml = getClass().getClassLoader().getResourceAsStream("mapper/feiying/FyMemberMapper.xml")) {
            assertNotNull(xml);
            new org.apache.ibatis.builder.xml.XMLMapperBuilder(xml, config, "mapper/feiying/FyMemberMapper.xml", config.getSqlFragments()).parse();
        }
    }
    private MemberIdentityService service() { return new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32])); }
    private String sample() {
        String first = "11010120000101001";
        int[] w = {7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2}; int sum = 0;
        for (int i = 0; i < 17; i++) sum += (first.charAt(i)-'0')*w[i];
        return first + "10X98765432".charAt(sum%11);
    }
    private FyMember input() {
        FyMember member = new FyMember(); member.setRealName("测试会员"); member.setIdCard(sample()); member.setIdentityConfirmed(true); return member;
    }
    @Test void encryptsAndMasksWithoutLeakingInSerialization() throws Exception {
        MemberIdentityService svc = service(); FyMember value = input(); svc.prepare(value, null);
        assertNotEquals(sample(), value.getIdCardCipher()); assertEquals(sample(), svc.decrypt(value.getIdCardCipher()));
        assertEquals("2000-01-01", value.getBirthday()); assertEquals("**************"+sample().substring(14), value.getIdCardMasked());
        java.lang.reflect.Field exportField = FyMember.class.getDeclaredField("idCardMasked"); exportField.setAccessible(true);
        assertEquals(value.getIdCardMasked(), exportField.get(value));
        ObjectMapper json = new ObjectMapper(); String result = json.writeValueAsString(value);
        assertFalse(result.contains(sample())); assertFalse(result.contains("idCardCipher")); assertFalse(result.contains("identityConsentTime"));
        FyMember second = input(); svc.prepare(second, null); assertNotEquals(value.getIdCardCipher(), second.getIdCardCipher());
        assertFalse(value.toString().contains(sample()));
        FyMember forged = json.readValue("{\"idCardCipher\":\"bad\",\"idCardLast4\":\"9999\"}", FyMember.class);
        assertNull(forged.getIdCardCipher()); assertNull(forged.getIdCardLast4());
    }
    @Test void rejectsInvalidNumbersDatesAndUnconsentedCollection() {
        MemberIdentityService svc = service(); FyMember value = input(); value.setIdentityConfirmed(false);
        assertThrows(ServiceException.class, () -> svc.prepare(value, null));
        assertThrows(ServiceException.class, () -> MemberIdentityService.validateIdCard(sample().substring(0,17)+"Z"));
        assertThrows(ServiceException.class, () -> MemberIdentityService.validateBirthday("2025-02-29"));
        assertThrows(ServiceException.class, () -> MemberIdentityService.validateBirthday(LocalDate.now().plusYears(1).toString()));
        FyMember noName = input(); noName.setRealName(""); assertThrows(ServiceException.class, () -> svc.prepare(noName,null));
        assertThrows(ServiceException.class, () -> new MemberIdentityService("").prepare(input(), null));
    }
    @Test void preservesExistingIdentityUnlessExplicitlyReplacedOrCleared() {
        MemberIdentityService svc = service(); FyMember current = input(); svc.prepare(current,null);
        FyMember rename = new FyMember(); rename.setNickName("新昵称"); svc.prepare(rename,current); assertNull(rename.getIdCardCipher());
        FyMember conflicting = new FyMember(); conflicting.setBirthday("2001-01-01"); assertThrows(ServiceException.class, () -> svc.prepare(conflicting,current));
        FyMember clear = new FyMember(); clear.setIdCard(""); clear.setBirthday(""); svc.prepare(clear,current); assertEquals("",clear.getIdCardCipher()); assertEquals("",clear.getIdCardLast4());
        MemberIdentityService wrongKey = new MemberIdentityService(Base64.getEncoder().encodeToString("12345678901234567890123456789012".getBytes()));
        assertThrows(ServiceException.class, () -> wrongKey.decrypt(current.getIdCardCipher()));
    }
    @Test void birthdayCalendarHandlesNewYearAndLeapDay() {
        assertEquals(1, MemberIdentityService.birthdayInDays("2000-01-01",LocalDate.of(2026,12,31)));
        assertEquals(0, MemberIdentityService.birthdayInDays("2000-02-29",LocalDate.of(2027,2,28)));
        assertEquals(1, MemberIdentityService.birthdayInDays("2000-02-29",LocalDate.of(2028,2,28)));
        assertEquals(365, MemberIdentityService.birthdayInDays("2000-02-29",LocalDate.of(2027,3,1)));
        FyMember query = new FyMember(); query.setBirthdayWindow("unexpected"); assertThrows(ServiceException.class, () -> MemberIdentityService.prepareBirthdayFilter(query));
    }
}
