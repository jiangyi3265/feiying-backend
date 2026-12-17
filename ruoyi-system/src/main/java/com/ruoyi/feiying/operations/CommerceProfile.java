package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Member-owned delivery addresses and the public, enabled store directory. */
@Service
@Transactional
public class CommerceProfile {
    private final OperationsStore db;
    public CommerceProfile(OperationsStore db) { this.db = db; }
    public List<Map<String,Object>> addresses(long member) {
        return db.list("select id,recipient,phone,address,is_default from fy_member_address where member_id=? order by is_default desc,id desc",member);
    }
    public Map<String,Object> save(long member, Map<String,Object> b) {
        db.required("select member_id from fy_member where member_id=? for update",member);
        String recipient=string(b,"recipient",1,40),phone=string(b,"phone",11,11),address=string(b,"address",5,300);
        check(phone.matches("1[3-9][0-9]{9}"),"请输入有效的手机号");
        Long id=b.get("id")==null?null:ranged(b,"id",1,Long.MAX_VALUE);
        if(id!=null) db.required("select id from fy_member_address where id=? and member_id=?",id,member);
        long count=db.count("select count(*) from fy_member_address where member_id=?",member);
        check(id!=null || count<20,"最多保存20个收货地址");
        boolean primary=flag(b,"is_default") || count==0 || (id!=null && db.count("select count(*) from fy_member_address where member_id=? and is_default=true and id<>?",member,id)==0);
        if(primary) db.update("update fy_member_address set is_default=false where member_id=?",member);
        if(id==null) id=db.insert("insert into fy_member_address(member_id,recipient,phone,address,is_default) values(?,?,?,?,?)",member,recipient,phone,address,primary);
        else db.update("update fy_member_address set recipient=?,phone=?,address=?,is_default=?,update_time=now() where id=? and member_id=?",recipient,phone,address,primary,id,member);
        return db.required("select id,recipient,phone,address,is_default from fy_member_address where id=? and member_id=?",id,member);
    }
    public void remove(long member,long id) {
        db.required("select member_id from fy_member where member_id=? for update",member);
        db.required("select id from fy_member_address where id=? and member_id=?",id,member);
        db.update("delete from fy_member_address where id=? and member_id=?",id,member);
        if(db.count("select count(*) from fy_member_address where member_id=? and is_default=true",member)==0) {
            Map<String,Object> latest=db.one("select id from fy_member_address where member_id=? order by id desc limit 1",member);
            if(latest!=null) db.update("update fy_member_address set is_default=true where id=? and member_id=?",latest.get("id"),member);
        }
    }
    public List<Map<String,Object>> stores() {
        return db.list("select id,name,city,address,phone,benefits,image,latitude,longitude,opening_hours,service_product_ids from fy_partner_store where enabled=true order by id desc limit 500");
    }
    public Map<String,Object> store(long id) {
        return db.required("select id,name,city,address,phone,benefits,image,latitude,longitude,opening_hours,service_product_ids from fy_partner_store where id=? and enabled=true",id);
    }
}
