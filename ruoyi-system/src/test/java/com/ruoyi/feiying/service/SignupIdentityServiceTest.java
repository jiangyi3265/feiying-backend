package com.ruoyi.feiying.service;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.alibaba.fastjson2.JSON;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.SignupCompanion;
import com.ruoyi.feiying.util.SignupCompanionsTypeHandler;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SignupIdentityServiceTest
{
    private final MemberIdentityService encryption = new MemberIdentityService(Base64.getEncoder().encodeToString(new byte[32]));
    private final SignupIdentityService service = new SignupIdentityService(encryption);
    private String number(int sequence) {
        String first = "11010120100101" + String.format("%03d", sequence);
        int[] weights = {7,9,10,5,8,4,2,1,6,3,7,9,10,5,8,4,2}; int sum=0;
        for (int i=0;i<17;i++) sum+=(first.charAt(i)-'0')*weights[i];
        return first + "10X98765432".charAt(sum%11);
    }
    private SignupCompanion input(int n) {
        SignupCompanion p=new SignupCompanion(); p.setName("测试同行人"+n); p.setRelation("子女"); p.setPhone("");
        p.setIdCard(number(n)); p.setIdentityConfirmed(true); return p;
    }
    private SignupCompanion masked(SignupCompanion p) throws Exception {
        ObjectMapper mapper=new ObjectMapper(); return mapper.readValue(mapper.writeValueAsString(p), SignupCompanion.class);
    }
    @Test void encryptedStorageAndMaskedApisCannotLeakOrAcceptInternalFields() throws Exception {
        SignupCompanion p=service.prepare(List.of(input(1)),2,null,true,false).get(0);
        String storage=SignupCompanionsTypeHandler.serialize(List.of(p));
        assertFalse(storage.contains(number(1))); assertTrue(storage.contains("idCardCipher"));
        SignupCompanion restored=SignupCompanionsTypeHandler.parse(storage).get(0);
        assertEquals(number(1),encryption.decrypt(restored.getIdCardCipher())); assertEquals("2010-01-01",restored.getBirthday());
        assertNotNull(restored.getIdentityConsentTime()); assertEquals(p,restored);
        ObjectMapper mapper=new ObjectMapper();
        for(String json:List.of(mapper.writeValueAsString(restored),JSON.toJSONString(restored))) {
            assertFalse(json.contains(number(1))); assertFalse(json.contains("idCardCipher")); assertFalse(json.contains("idCardLast4"));
            assertFalse(json.contains("identityConsentTime")); assertTrue(json.contains("**************"));
        }
        SignupCompanion spoof=mapper.readValue("{\"idCardCipher\":\"spoof\",\"idCardLast4\":\"1234\",\"birthday\":\"2000-01-01\"}",SignupCompanion.class);
        assertNull(spoof.getIdCardCipher()); assertNull(spoof.getIdCardLast4()); assertNull(spoof.getBirthday());
        assertFalse(SignupCompanionsTypeHandler.serialize(List.of(input(1))).contains(number(1)));
    }
    @Test void changedNamesRequireReconfirmedIdAndReorderingKeepsBindings() throws Exception {
        List<SignupCompanion> saved=service.prepare(List.of(input(1),input(2)),3,null,true,false);
        List<SignupCompanion> reordered=service.prepare(List.of(masked(saved.get(1)),masked(saved.get(0))),3,saved,true,false);
        assertEquals(number(2),encryption.decrypt(reordered.get(0).getIdCardCipher()));
        SignupCompanion renamed=masked(saved.get(0)); renamed.setName("另一位测试人");
        assertThrows(ServiceException.class,()->service.prepare(List.of(renamed),2,saved,true,false));
        renamed.setIdCard(number(3)); renamed.setIdentityConfirmed(true);
        assertEquals(number(3),encryption.decrypt(service.prepare(List.of(renamed),2,saved,true,false).get(0).getIdCardCipher()));
    }
    @Test void createAndUpdateRetriesPreserveCipherAndEquality() {
        List<SignupCompanion> saved=service.prepare(List.of(input(1)),2,null,true,false);
        assertEquals(saved,service.prepare(List.of(input(1)),2,saved,true,true));
        assertEquals(saved,service.prepare(List.of(input(1)),2,saved,true,false));
        assertEquals(saved.get(0).getCompanionId(),service.prepare(List.of(input(1)),2,saved,true,true).get(0).getCompanionId());
    }
    @Test void missingInvalidDuplicateAndUnconsentedNumbersAreRejected() {
        SignupCompanion p=input(1); p.setIdCard(""); assertThrows(ServiceException.class,()->service.prepare(List.of(p),2,null,true,false));
        p.setIdCard(number(1)); p.setIdentityConfirmed(false); assertThrows(ServiceException.class,()->service.prepare(List.of(p),2,null,true,false));
        p.setIdentityConfirmed(true); p.setIdCard("110101201001010019"); assertThrows(ServiceException.class,()->service.prepare(List.of(p),2,null,true,false));
        SignupCompanion duplicate=input(2); duplicate.setIdCard(number(1)); assertThrows(ServiceException.class,()->service.prepare(List.of(input(1),duplicate),3,null,true,false));
    }
    @Test void foreignIdsAndDuplicatePersonIdsAreRejected() throws Exception {
        List<SignupCompanion> saved=service.prepare(List.of(input(1)),2,null,true,false);
        SignupCompanion foreign=input(2); foreign.setCompanionId(UUID.randomUUID().toString());
        assertThrows(ServiceException.class,()->service.prepare(List.of(foreign),2,saved,true,false));
        SignupCompanion one=masked(saved.get(0)),two=masked(saved.get(0));
        assertThrows(ServiceException.class,()->service.prepare(List.of(one,two),3,saved,true,false));
    }
    @Test void legacyRosterIsReadableAndOldClientsCannotEraseIdentities() {
        List<SignupCompanion> legacy=SignupCompanionsTypeHandler.parse("[{\"name\":\"旧同行人\",\"relation\":\"朋友\",\"phone\":\"\"}]");
        assertEquals("",legacy.get(0).getIdCardMasked());
        assertEquals(legacy,service.prepare(legacy,2,legacy,false,false));
        List<SignupCompanion> saved=service.prepare(List.of(input(1)),2,null,true,false);
        SignupCompanion oldClient=input(1); oldClient.setIdCard(null);
        assertThrows(ServiceException.class,()->service.prepare(List.of(oldClient),2,saved,false,false));
        assertEquals(Collections.emptyList(),service.prepare(Collections.emptyList(),1,saved,true,false));
    }
}
