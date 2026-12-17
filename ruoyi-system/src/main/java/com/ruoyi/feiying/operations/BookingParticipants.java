package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import com.ruoyi.feiying.service.MemberIdentityService;

/** Account-owned reusable participants. Identity numbers never leave this service. */
public final class BookingParticipants {
    private final OperationsStore db;
    private final MemberIdentityService identity;
    public BookingParticipants(OperationsStore db, MemberIdentityService identity) { this.db=db; this.identity=identity; }

    private Map<String,Object> owner(long member) {
        return db.required("select real_name,id_card_cipher,identity_consent_time from fy_member where member_id=? and status='0' and del_flag='0'",member);
    }
    private String fingerprint(String value) {
        try {
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder();for(int i=0;i<12;i++)out.append(String.format("%02x",bytes[i]));return out.toString();
        } catch(Exception e) { throw new IllegalStateException(e); }
    }
    private String selfRef(Map<String,Object> row) { return "SELF:"+fingerprint(text(row,"real_name")+":"+text(row,"id_card_cipher")); }
    private Map<String,Object> self(Map<String,Object> row) {
        check(!text(row,"real_name").isEmpty()&&!text(row,"id_card_cipher").isEmpty()&&row.get("identity_consent_time")!=null,"请先完善本人的姓名和身份证资料");
        return map("name",text(row,"real_name"),"id_card",identity.decrypt(text(row,"id_card_cipher")),"relation","本人");
    }
    private void add(List<Map<String,Object>> result,Set<String> seen,String ref,Map<String,Object> person,boolean own) {
        String number=text(person,"id_card");
        String birthday=MemberIdentityService.validateIdCard(number);
        if(text(person,"name").isEmpty()||!seen.add(number))return;
        result.add(map("ref",ref,"name",text(person,"name"),"id_card_masked","**************"+number.substring(14),
                       "birthday",birthday,"relation",text(person,"relation"),"is_self",own));
    }
    private Map<String,Object> legacyPerson(Map<String,Object> person) {
        check(!text(person,"idCardCipher").isEmpty()&&person.get("identityConsentTime")!=null,"该参加人尚未完善身份证资料，请重新填写");
        return map("name",text(person,"name"),"id_card",identity.decrypt(text(person,"idCardCipher")),"relation",text(person,"relation"));
    }
    public List<Map<String,Object>> list(long member) {
        Map<String,Object> profile=owner(member);List<Map<String,Object>> result=new ArrayList<>();Set<String> seen=new HashSet<>();
        if(!text(profile,"real_name").isEmpty()&&!text(profile,"id_card_cipher").isEmpty()&&profile.get("identity_consent_time")!=null)
            add(result,seen,selfRef(profile),self(profile),true);
        for(Map<String,Object> booking:db.list("select id,roster_cipher from fy_trip_booking where member_id=? order by id desc limit 100",member)) {
            List<Map<String,Object>> people=array(identity.decrypt(text(booking,"roster_cipher")));
            for(int i=0;i<people.size();i++) {
                Map<String,Object> p=people.get(i);if(text(p,"consented_at").isEmpty())continue;
                add(result,seen,"BOOKING:"+number(booking,"id")+":"+i+":"+fingerprint(text(booking,"roster_cipher")),p,false);
                if(result.size()>=50)return result;
            }
        }
        for(Map<String,Object> signup:db.list("select signup_id,companions from fy_signup where member_id=? and del_flag='0' and companions is not null order by signup_id desc limit 100",member)) {
            if(text(signup,"companions").isEmpty())continue;
            List<Map<String,Object>> people=array(text(signup,"companions"));
            for(int i=0;i<people.size()&&i<7;i++) {
                Map<String,Object> p=people.get(i);if(text(p,"idCardCipher").isEmpty()||p.get("identityConsentTime")==null)continue;
                add(result,seen,"SIGNUP:"+number(signup,"signup_id")+":"+i+":"+fingerprint(text(signup,"companions")),legacyPerson(p),false);
                if(result.size()>=50)return result;
            }
        }
        return result;
    }
    public List<Map<String,Object>> resolve(long member,Object raw) {
        List<Map<String,Object>> input=array(json(raw));check(!input.isEmpty()&&input.size()<=8,"请选择1至8位参加人");
        List<Map<String,Object>> result=new ArrayList<>();
        for(Map<String,Object> inputPerson:input) {
            Map<String,Object> person=new LinkedHashMap<>(inputPerson);String ref=text(person,"participant_ref");
            if(!ref.isEmpty()) {
                check(flag(person,"consent"),"请确认本人或监护人同意使用本次保险资料");
                Map<String,Object> saved;
                if(ref.startsWith("SELF:")) {
                    Map<String,Object> profile=owner(member);check(selfRef(profile).equals(ref),"本人资料已更新，请重新选择参加人");saved=self(profile);
                } else if(ref.startsWith("SIGNUP:")) {
                    check(ref.matches("SIGNUP:[1-9][0-9]{0,17}:[0-6]:[0-9a-f]{24}"),"参加人选项无效，请重新选择");
                    String[] parts=ref.split(":");
                    Map<String,Object> signup=db.required("select companions from fy_signup where signup_id=? and member_id=? and del_flag='0'",Long.parseLong(parts[1]),member);
                    check(fingerprint(text(signup,"companions")).equals(parts[3]),"参加人资料已更新，请重新选择");
                    List<Map<String,Object>> people=array(text(signup,"companions"));int index=Integer.parseInt(parts[2]);
                    check(index<people.size(),"参加人选项已失效，请重新选择");saved=legacyPerson(people.get(index));
                } else {
                    check(ref.matches("BOOKING:[1-9][0-9]{0,17}:[0-7]:[0-9a-f]{24}"),"参加人选项无效，请重新选择");
                    String[] parts=ref.split(":");
                    Map<String,Object> booking=db.required("select roster_cipher from fy_trip_booking where id=? and member_id=?",Long.parseLong(parts[1]),member);
                    check(fingerprint(text(booking,"roster_cipher")).equals(parts[3]),"参加人资料已更新，请重新选择");
                    List<Map<String,Object>> people=array(identity.decrypt(text(booking,"roster_cipher")));int index=Integer.parseInt(parts[2]);
                    check(index<people.size(),"参加人选项已失效，请重新选择");saved=people.get(index);
                    check(!text(saved,"consented_at").isEmpty(),"该参加人尚未确认资料用途，请重新填写");
                }
                person.put("name",text(saved,"name"));person.put("id_card",text(saved,"id_card"));
                if(text(person,"relation").isEmpty())person.put("relation",text(saved,"relation"));
                person.remove("participant_ref");
            }
            result.add(person);
        }
        return result;
    }
}
