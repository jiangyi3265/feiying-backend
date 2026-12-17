package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Imported testimonials never enter fy_trip_review, payments or participation statistics. */
@Service
@Transactional
public class HistoricalReviews {
    private final OperationsStore db;
    public HistoricalReviews(OperationsStore db) { this.db = db; }

    public List<Map<String,Object>> list() {
        return db.list("select r.*,a.title from fy_historical_review r join fy_activity a on a.activity_id=r.activity_id order by r.id desc limit 500");
    }

    public List<Map<String,Object>> published(long activityId) {
        // Explicit allowlist: authorization evidence and administrator identities stay private.
        List<Map<String,Object>> rows=db.list("select r.id,r.display_name,r.source_name,r.travel_date,r.content,'HISTORICAL' source_type from fy_historical_review r join fy_activity a on a.activity_id=r.activity_id where r.activity_id=? and a.status='0' and a.del_flag='0' and r.visible=true and r.authorization_confirmed=true order by r.travel_date desc,r.id desc limit 50", activityId);
        rows.forEach(r->r.put("travel_date",r.get("travel_date").toString()));
        return rows;
    }

    public long save(Map<String,Object> b, String actor) {
        long activityId=ranged(b,"activity_id",1,Long.MAX_VALUE);
        String name=field(b,"display_name","客户称呼",1,40), source=field(b,"source_name","评价来源",1,100);
        String content=field(b,"content","评价原文",1,2000), note=field(b,"authorization_note","授权记录",2,1000);
        LocalDate travel=day(b,"travel_date","出行日期"), authorized=day(b,"authorized_on","授权日期");
        check(Boolean.TRUE.equals(b.get("authorization_confirmed")),"请确认已取得客户对评价原文、称呼和来源的展示授权");
        String key=field(b,"import_key","导入标识",8,64);
        check(key.matches("[A-Za-z0-9_-]+"),"导入标识格式不正确");
        // Lock also serializes a retried create request without adding duplicate testimonials.
        db.required("select activity_id from fy_activity where activity_id=? and del_flag='0' for update",activityId);
        if(b.get("id")==null) {
            Map<String,Object> prior=db.one("select * from fy_historical_review where import_key=?",key);
            if(prior!=null) {
                check(number(prior,"activity_id")==activityId && text(prior,"content").equals(content)
                    && text(prior,"display_name").equals(name) && text(prior,"source_name").equals(source)
                    && text(prior,"travel_date").equals(travel.toString()) && text(prior,"authorized_on").equals(authorized.toString())
                    && text(prior,"authorization_note").equals(note) && flag(prior,"authorization_confirmed"),"此导入请求已保存，请刷新列表后编辑");
                return number(prior,"id");
            }
            long id=db.insert("insert into fy_historical_review(import_key,activity_id,display_name,source_name,travel_date,content,authorization_confirmed,authorized_on,authorization_note,visible,revision,created_by,updated_by,create_time,update_time) values(?,?,?,?,?,?,true,?,?,false,1,?,?,?,?)",
                key,activityId,name,source,travel,content,authorized,note,actor,actor,now(),now());
            audit(actor,"IMPORT_HISTORICAL_REVIEW",id,"录入历史客户评价，已确认展示授权，等待发布");
            return id;
        }
        long id=number(b,"id");
        Map<String,Object> prior=locked(id,b);
        check(text(prior,"import_key").equals(key),"导入标识不可修改");
        db.update("update fy_historical_review set activity_id=?,display_name=?,source_name=?,travel_date=?,content=?,authorization_confirmed=true,authorized_on=?,authorization_note=?,visible=false,revision=revision+1,updated_by=?,update_time=? where id=?",
            activityId,name,source,travel,content,authorized,note,actor,now(),id);
        audit(actor,"EDIT_HISTORICAL_REVIEW",id,"更新原文或授权资料，已转为待发布");
        return id;
    }

    public void action(long id,Map<String,Object> b,String actor) {
        String action=text(b,"action");
        check(Arrays.asList("publish","hide","withdraw").contains(action),"历史评价操作不支持");
        Map<String,Object> r=locked(id,b);
        String reason=field(b,"reason","操作原因",2,500);
        if("publish".equals(action)) {
            check(flag(r,"authorization_confirmed"),"客户授权已撤回，请重新取得授权并编辑保存");
            db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'",r.get("activity_id"));
            db.update("update fy_historical_review set visible=true,revision=revision+1,updated_by=?,update_time=? where id=?",actor,now(),id);
        } else {
            db.update("update fy_historical_review set visible=false,authorization_confirmed=?,revision=revision+1,updated_by=?,update_time=? where id=?",
                !"withdraw".equals(action)&&flag(r,"authorization_confirmed"),actor,now(),id);
        }
        audit(actor,"HISTORICAL_REVIEW_"+action.toUpperCase(Locale.ROOT),id,reason);
    }

    private Map<String,Object> locked(long id,Map<String,Object> b) {
        Map<String,Object> row=db.required("select * from fy_historical_review where id=? for update",id);
        check(number(row,"revision")==number(b,"revision"),"记录已被更新，请刷新后重新操作");
        return row;
    }
    private void audit(String actor,String action,long id,String detail) {
        db.update("insert into fy_operations_audit(actor,action,business_id,detail) values(?,?,?,?)",actor,action,id,detail);
    }
    private static String field(Map<String,Object> b,String key,String label,int min,int max) {
        String value=text(b,key);
        check(value.length()>=min&&value.length()<=max&&!value.chars().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'),label+"请填写"+min+"至"+max+"个字");
        return value;
    }
    private static LocalDate day(Map<String,Object> b,String key,String label) {
        LocalDate d;
        try { d=LocalDate.parse(text(b,key)); } catch(Exception ex) { throw new com.ruoyi.common.exception.ServiceException("请填写有效的"+label); }
        check(d.getYear()>=1900&&!d.isAfter(now().toLocalDate()),label+"不能晚于今天");
        return d;
    }
}
