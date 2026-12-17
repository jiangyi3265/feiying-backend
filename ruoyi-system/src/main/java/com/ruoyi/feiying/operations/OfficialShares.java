package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Platform-authored route notes never enter customer reviews or reputation statistics. */
@Service
@Transactional
public class OfficialShares {
    private final OperationsStore db;
    private static final ObjectMapper JSON=new ObjectMapper();
    public OfficialShares(OperationsStore db){this.db=db;}

    public List<Map<String,Object>> list(){
        List<Map<String,Object>> rows=db.list("select s.*,a.title from fy_official_share s join fy_activity a on a.activity_id=s.activity_id order by s.id desc limit 500");
        rows.forEach(this::decode);return rows;
    }
    @Transactional(readOnly=true)
    public Map<String,Object> published(long activity,long before){
        check(activity>0&&before>=0,"请选择有效路线");
        List<Map<String,Object>> rows=db.list("select s.id,s.heading,s.content,s.images,s.published_at from fy_official_share s join fy_activity a on a.activity_id=s.activity_id where s.activity_id=? and a.status='0' and a.del_flag='0' and s.visible=true and (?=0 or s.id<?) order by s.id desc limit 11",activity,before,before);
        boolean more=rows.size()>10;if(more)rows.remove(10);
        for(Map<String,Object> row:rows){decode(row);row.put("source_type","OFFICIAL");row.put("publisher_name","寰球户外生态");Object date=row.remove("published_at");row.put("published_on",date==null?"":date.toString().substring(0,10));}
        return map("items",rows,"has_more",more,"next_before_id",more?rows.get(rows.size()-1).get("id"):null);
    }
    public long save(Map<String,Object> b,String actor){
        long activity=ranged(b,"activity_id",1,Long.MAX_VALUE);
        String heading=string(b,"heading",0,60),content=string(b,"content",1,2000),key=string(b,"request_key",8,64);
        check(key.matches("[A-Za-z0-9_-]+"),"保存标识格式不正确");
        check(b.get("publish") instanceof Boolean,"请选择保存草稿或发布分享");
        boolean publish=Boolean.TRUE.equals(b.get("publish"));String images=json(validateImages(b.get("images")));
        Map<String,Object> activityRow=db.required("select activity_id,status from fy_activity where activity_id=? and del_flag='0' for update",activity);
        check(!publish||"0".equals(text(activityRow,"status")),"路线发布后才能发布官方分享，可先保存草稿");
        if(b.get("id")==null){
            Map<String,Object> prior=db.one("select * from fy_official_share where request_key=?",key);
            if(prior!=null){
                check(number(prior,"activity_id")==activity&&text(prior,"heading").equals(heading)&&text(prior,"content").equals(content)&&text(prior,"images").equals(images)&&flag(prior,"visible")==publish,"这条分享已保存，请刷新列表后编辑");return number(prior,"id");
            }
            long id=db.insert("insert into fy_official_share(request_key,activity_id,heading,content,images,visible,published_at,revision,created_by,updated_by,create_time,update_time) values(?,?,?,?,?,?,?,1,?,?,?,?)",key,activity,heading,content,images,publish,publish?now():null,actor,actor,now(),now());
            audit(actor,publish?"OFFICIAL_SHARE_PUBLISH":"OFFICIAL_SHARE_DRAFT",id);return id;
        }
        long id=ranged(b,"id",1,Long.MAX_VALUE);Map<String,Object> prior=locked(id,b);
        check(text(prior,"request_key").equals(key),"保存标识不可修改");
        db.update("update fy_official_share set activity_id=?,heading=?,content=?,images=?,visible=?,published_at=?,revision=revision+1,updated_by=?,update_time=? where id=?",activity,heading,content,images,publish,publish?now():prior.get("published_at"),actor,now(),id);
        audit(actor,publish?"OFFICIAL_SHARE_PUBLISH":"OFFICIAL_SHARE_DRAFT",id);return id;
    }
    public void action(long id,Map<String,Object> b,String actor){
        String action=text(b,"action");check(Arrays.asList("publish","hide").contains(action),"官方分享操作不支持");
        Map<String,Object> row=locked(id,b);boolean publish="publish".equals(action);
        if(publish)db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'",row.get("activity_id"));
        db.update("update fy_official_share set visible=?,published_at=?,revision=revision+1,updated_by=?,update_time=? where id=?",publish,publish?now():row.get("published_at"),actor,now(),id);
        audit(actor,"OFFICIAL_SHARE_"+action.toUpperCase(Locale.ROOT),id);
    }
    private Map<String,Object> locked(long id,Map<String,Object> b){
        Map<String,Object> row=db.required("select * from fy_official_share where id=? for update",id);
        check(number(row,"revision")==ranged(b,"revision",1,Integer.MAX_VALUE),"记录已被更新，请刷新后重新操作");return row;
    }
    private static List<String> validateImages(Object raw){
        check(raw instanceof List,"图片格式不正确");List<?> images=(List<?>)raw;check(images.size()<=9,"最多上传9张图片");List<String> result=new ArrayList<>();
        for(Object item:images){
            check(item instanceof String,"图片地址格式不正确");String path=((String)item).trim();
            // CommonController keeps the original filename: Chinese, spaces and camera
            // suffixes such as " (1)" must survive upload -> publish without re-uploading.
            // Keep the upload root and image suffix, and reject URL/path interpretation.
            check(path.length()<=500&&path.matches("/profile/upload/[^\\p{Cntrl}\\\\%?#<>\"|:;]+\\.(?i:png|jpe?g)")
                &&!path.contains("..")&&!path.contains("//")&&!path.contains("/./"),"请选择后台上传的 JPG 或 PNG 图片");
            check(!result.contains(path),"请勿重复添加同一张图片");result.add(path);
        }return result;
    }
    private void decode(Map<String,Object> row){try{row.put("images",JSON.readValue(text(row,"images"),List.class));}catch(Exception e){throw new ServiceException("分享图片资料格式错误");}}
    private void audit(String actor,String action,long id){db.update("insert into fy_operations_audit(actor,action,business_id,detail) values(?,?,?,?)",actor,action,id,"平台官方路线图文，不计入客户评价统计");}
}
