package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class OperationsMessagesTest {
    RegressionDatabase db;OperationsMessages service;MockEnvironment env;MockRestServiceServer http;
    @BeforeEach void setup(){db=new RegressionDatabase();db.schema(
        "create table fy_member_notice(id bigint primary key,member_id bigint,kind varchar(24),title varchar(100),body varchar(500),page varchar(100),push_status varchar(20),attempts int default 0,error_message varchar(500))",
        "create table fy_member_wechat(member_id bigint,app_id varchar(100),open_id varchar(100))");
        db.jdbc.update("insert into fy_member_notice(id,member_id,kind,title,body,page,push_status) values(1,1,'BIRTHDAY','生日快乐','测试生日祝福','pages/member/notices','PENDING')");
        env=new MockEnvironment().withProperty("FEIYING_WECHAT_APP_ID","test-app").withProperty("FEIYING_WECHAT_APP_SECRET","test-secret");service=new OperationsMessages(env,db.store);
        http=MockRestServiceServer.createServer((RestTemplate)ReflectionTestUtils.getField(service,"http"));
    }
    void configured(){env.withProperty("FEIYING_SUBSCRIBE_ENABLED","true").withProperty("FEIYING_SUBSCRIBE_TEMPLATES_JSON",json(map("BIRTHDAY",map("id","test-template","fields",map("thing1","title","thing2","body","date3","date")))));}
    void send(){ReflectionTestUtils.invokeMethod(service,"send",db.store.required("select * from fy_member_notice where id=1"));}
    String status(){return text(db.store.required("select push_status from fy_member_notice where id=1"),"push_status");}
    @Test void noTemplateOrNoWeChatBindingKeepsNoticeWithoutMakingHttpRequests(){assertTrue(service.settings().isEmpty());send();assertEquals("SKIPPED",status());configured();db.jdbc.update("update fy_member_notice set push_status='PENDING'");send();assertEquals("SKIPPED",status());http.verify();}
    @Test void configuredBirthdayBuildsTemplateFieldsAndDoesNotDuplicateSend(){
        configured();db.jdbc.update("insert into fy_member_wechat values(1,'test-app','test-openid')");
        http.expect(requestTo("https://api.weixin.qq.com/cgi-bin/stable_token")).andRespond(withSuccess("{\"access_token\":\"test-token\",\"expires_in\":7200}",MediaType.APPLICATION_JSON));
        http.expect(requestTo("https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=test-token")).andExpect(jsonPath("$.touser").value("test-openid")).andExpect(jsonPath("$.template_id").value("test-template")).andExpect(jsonPath("$.data.thing1.value").value("生日快乐")).andRespond(withSuccess("{\"errcode\":0}",MediaType.APPLICATION_JSON));
        send();send();assertEquals("SENT",status());assertEquals(1,db.store.count("select attempts from fy_member_notice"));http.verify();
    }
    @Test void weChatRefusalIsNotReportedAsDelivered(){
        configured();db.jdbc.update("insert into fy_member_wechat values(1,'test-app','test-openid')");
        http.expect(requestTo("https://api.weixin.qq.com/cgi-bin/stable_token")).andRespond(withSuccess("{\"access_token\":\"test-token\",\"expires_in\":7200}",MediaType.APPLICATION_JSON));
        http.expect(requestTo("https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=test-token")).andRespond(withSuccess("{\"errcode\":43101}",MediaType.APPLICATION_JSON));
        send();assertEquals("FAILED",status());assertEquals(1,db.store.count("select count(*) from fy_member_notice"));http.verify();
    }
}
