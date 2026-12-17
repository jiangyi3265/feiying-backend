package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/** In-app notices always work. Subscribe messages require the user's WeChat authorization and an approved template. */
@Service
public class OperationsMessages {
    private final Environment env;private final OperationsStore db;private final RestTemplate http;private String token="";private long expires;
    public OperationsMessages(Environment env,OperationsStore db){this.env=env;this.db=db;SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(8000);factory.setReadTimeout(10000);http=new RestTemplate(factory);}
    private Map<String,Object> templates(){return object(env.getProperty("FEIYING_SUBSCRIBE_TEMPLATES_JSON","{}"));}
    public Map<String,Object> settings(){Map<String,Object> result=new LinkedHashMap<>();if(env.getProperty("FEIYING_SUBSCRIBE_ENABLED",Boolean.class,false))for(Map.Entry<String,Object> entry:templates().entrySet())result.put(entry.getKey(),text(object(json(entry.getValue())),"id"));return result;}
    @SuppressWarnings("unchecked") private synchronized String token(){if(expires>System.currentTimeMillis())return token;Map<String,Object> r=http.postForObject("https://api.weixin.qq.com/cgi-bin/stable_token",map("grant_type","client_credential","appid",env.getProperty("FEIYING_WECHAT_APP_ID",""),"secret",env.getProperty("FEIYING_WECHAT_APP_SECRET","")),Map.class);check(r!=null&&r.containsKey("access_token"),"微信通知令牌获取失败");token=text(r,"access_token");expires=System.currentTimeMillis()+(number(r,"expires_in")-120)*1000;return token;}
    @Scheduled(fixedDelay=60000,initialDelay=45000)
    public void tick(){if(!env.getProperty("FEIYING_OPERATIONS_ENABLED",Boolean.class,false)||!env.getProperty("FEIYING_SUBSCRIBE_ENABLED",Boolean.class,false))return;
        db.update("update fy_member_notice set push_status='EXPIRED' where push_status='PENDING' and create_time<date_sub(now(),interval 1 day)");
        db.update("update fy_member_notice set push_status='UNKNOWN',error_message='发送结果未确认，保留站内通知' where push_status='SENDING' and create_time<date_sub(now(),interval 1 day)");
        for(Map<String,Object> n:db.list("select * from fy_member_notice where push_status='PENDING' order by id limit 30"))send(n);
    }
    @SuppressWarnings("unchecked") private void send(Map<String,Object> n){
        try{Object rule=templates().get(text(n,"kind"));if(rule==null){db.update("update fy_member_notice set push_status='SKIPPED',error_message='未配置该类订阅模板，保留站内消息' where id=? and push_status='PENDING'",n.get("id"));return;}Map<String,Object> template=object(json(rule));Map<String,Object> binding=db.one("select open_id from fy_member_wechat where app_id=? and member_id=?",env.getProperty("FEIYING_WECHAT_APP_ID",""),n.get("member_id"));if(binding==null){db.update("update fy_member_notice set push_status='SKIPPED',error_message='会员未绑定微信，保留站内消息' where id=? and push_status='PENDING'",n.get("id"));return;}
            Map<String,Object> data=new LinkedHashMap<>(),fields=object(json(template.get("fields")));for(Map.Entry<String,Object> field:fields.entrySet()){String source=String.valueOf(field.getValue());check(Arrays.asList("title","body","date").contains(source),"通知字段映射不支持");String value="date".equals(source)?now().toLocalDate().toString():text(n,source);int max=field.getKey().startsWith("thing")?20:field.getKey().startsWith("phrase")?5:32;data.put(field.getKey(),map("value",value.substring(0,Math.min(max,value.length()))));}
            String access=token();if(db.update("update fy_member_notice set push_status='SENDING',attempts=attempts+1 where id=? and push_status='PENDING'",n.get("id"))!=1)return;
            Map<String,Object> response=http.postForObject("https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token="+access,map("touser",binding.get("open_id"),"template_id",template.get("id"),"page",n.get("page"),"data",data),Map.class);
            boolean ok=response!=null&&response.containsKey("errcode")&&number(response,"errcode")==0;
            db.update("update fy_member_notice set push_status=?,error_message=? where id=?",ok?"SENT":"FAILED",ok?null:"微信未接受通知，错误码："+(response==null?"unknown":text(response,"errcode")),n.get("id"));
        }catch(Exception e){db.update("update fy_member_notice set push_status=if(push_status='SENDING','UNKNOWN',push_status),error_message='通知配置或渠道响应未确认；可查看站内通知' where id=?",n.get("id"));}
    }
}
