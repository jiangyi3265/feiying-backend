package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class DiscoveryContent {
    private final OperationsStore db;
    public DiscoveryContent(OperationsStore db){this.db=db;}
    public List<Map<String,Object>> published(){return db.list("select c.id,c.kind,c.title,c.image,c.activity_id from fy_discover_content c join fy_activity a on a.activity_id=c.activity_id where c.enabled=true and a.status='0' and a.del_flag='0' order by c.order_num,c.id limit 40");}
    public Map<Long,Long> heat(){Map<Long,Long> result=new HashMap<>();for(Map<String,Object> row:db.list("select target_id activity_id,count(*) heat from fy_favorite where target_type='activity' group by target_id"))result.put(number(row,"activity_id"),number(row,"heat"));return result;}
    public void save(Map<String,Object> b){
        String kind=string(b,"kind",1,20),title=string(b,"title",1,100),image=string(b,"image",1,500);
        check(Arrays.asList("BANNER","RECAP").contains(kind),"请选择首页轮播或精彩回顾");
        image=com.ruoyi.feiying.util.MediaPath.normalize(image,"图片");
        long activity=ranged(b,"activity_id",1,Long.MAX_VALUE),order=ranged(b,"order_num",0,10000);
        db.required("select activity_id from fy_activity where activity_id=? and del_flag='0'",activity);
        if(b.get("id")==null)db.insert("insert into fy_discover_content(kind,title,image,activity_id,order_num,enabled) values(?,?,?,?,?,?)",kind,title,image,activity,order,flag(b,"enabled"));
        else check(db.update("update fy_discover_content set kind=?,title=?,image=?,activity_id=?,order_num=?,enabled=? where id=?",kind,title,image,activity,order,flag(b,"enabled"),number(b,"id"))==1,"首页内容不存在");
    }
}
