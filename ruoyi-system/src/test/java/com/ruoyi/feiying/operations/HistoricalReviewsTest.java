package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.nio.file.*;
import java.util.*;
import com.ruoyi.common.exception.ServiceException;
import org.junit.jupiter.api.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

class HistoricalReviewsTest {
    RegressionDatabase db; HistoricalReviews reviews;
    @BeforeEach void setup() {
        db=new RegressionDatabase();
        db.schema("create table fy_activity(activity_id bigint primary key,title varchar(100),status varchar(1),del_flag varchar(1))",
            "create table fy_operations_audit(id bigint auto_increment primary key,actor varchar(64),action varchar(64),business_id bigint,detail varchar(1000))");
        Path migration=Paths.get("../sql/feiying_migration_20261028_historical_reviews.sql");
        if(!Files.exists(migration))migration=Paths.get("sql/feiying_migration_20261028_historical_reviews.sql");
        new ResourceDatabasePopulator(new FileSystemResource(migration)).execute(db.source);
        // Run twice to verify deployment can be retried safely.
        new ResourceDatabasePopulator(new FileSystemResource(migration)).execute(db.source);
        db.jdbc.update("insert into fy_activity values(1,'真实路线','0','0'),(2,'未发布路线','1','0'),(3,'已删除路线','0','2')");
        reviews=db.transactional(new HistoricalReviews(db.store));
    }
    Map<String,Object> body() { return map("import_key",UUID.randomUUID().toString(),"activity_id",1,"display_name","匿名车友","source_name","行程回访问卷","travel_date","2025-10-01","content","路线风景很好，也希望增加休息时间。","authorization_confirmed",true,"authorized_on","2026-01-02","authorization_note","授权凭证归档编号 C-123，仅供内部查看"); }
    void action(long id,String action) { reviews.action(id,map("action",action,"reason","客户授权已核对","revision",db.store.required("select revision from fy_historical_review where id=?",id).get("revision")),"admin"); }
    @Test void importsWithoutBookingButStaysUnpublishedAndAudited() {
        long id=reviews.save(body(),"admin");assertEquals(1,reviews.list().size());assertTrue(reviews.published(1).isEmpty());
        assertEquals(1,db.store.count("select count(*) from fy_operations_audit where business_id=?",id));
    }
    @Test void publicFieldsExcludeAuthorizationEvidenceAndAdminIdentity() {
        long id=reviews.save(body(),"admin");action(id,"publish");Map<String,Object> r=reviews.published(1).get(0);
        assertEquals(new HashSet<>(Arrays.asList("id","display_name","source_name","travel_date","content","source_type")),r.keySet());
        assertEquals("HISTORICAL",r.get("source_type"));assertEquals("2025-10-01",r.get("travel_date"));
        assertFalse(r.toString().contains("C-123"));assertTrue(reviews.published(2).isEmpty());
    }
    @Test void rejectsAbsentOrCoercedConsent() {
        for(Object consent:Arrays.asList(false,"true",1)) {Map<String,Object> b=body();b.put("authorization_confirmed",consent);assertThrows(ServiceException.class,()->reviews.save(b,"admin"));}
        Map<String,Object> b=body();b.remove("authorization_confirmed");assertThrows(ServiceException.class,()->reviews.save(b,"admin"));assertTrue(reviews.list().isEmpty());
    }
    @Test void rejectsMissingSourceContentAndEvidence() {
        for(String key:Arrays.asList("source_name","content","authorization_note","display_name")) {Map<String,Object> b=body();b.put(key,"  ");assertThrows(ServiceException.class,()->reviews.save(b,"admin"));}
    }
    @Test void rejectsImpossibleOrFutureDates() {
        for(String key:Arrays.asList("travel_date","authorized_on"))for(String value:Arrays.asList("2026-02-30",now().toLocalDate().plusDays(1).toString(),"")) {Map<String,Object> b=body();b.put(key,value);assertThrows(ServiceException.class,()->reviews.save(b,"admin"));}
    }
    @Test void rejectsOversizedContentAndInvalidActivity() {
        Map<String,Object> b=body();b.put("content",String.join("",Collections.nCopies(2001,"长")));assertThrows(ServiceException.class,()->reviews.save(b,"admin"));
        for(int activity:Arrays.asList(3,999)){Map<String,Object> bad=body();bad.put("activity_id",activity);assertThrows(ServiceException.class,()->reviews.save(bad,"admin"));}
    }
    @Test void retryIsIdempotentAndChangedPayloadCannotReuseKey() {
        Map<String,Object> b=body();long id=reviews.save(b,"admin");assertEquals(id,reviews.save(b,"admin"));assertEquals(1,reviews.list().size());
        b.put("source_name","其他来源");assertThrows(ServiceException.class,()->reviews.save(b,"admin"));
    }
    @Test void withdrawalImmediatelyRemovesPublicTextAndPreventsRepublishing() {
        long id=reviews.save(body(),"admin");action(id,"publish");action(id,"withdraw");assertTrue(reviews.published(1).isEmpty());
        assertThrows(ServiceException.class,()->action(id,"publish"));assertFalse(flag(reviews.list().get(0),"authorization_confirmed"));
    }
    @Test void hideDoesNotDestroyEvidenceAndCanRepublish() {
        long id=reviews.save(body(),"admin");action(id,"publish");action(id,"hide");assertTrue(reviews.published(1).isEmpty());
        assertTrue(text(reviews.list().get(0),"authorization_note").contains("C-123"));action(id,"publish");assertEquals(1,reviews.published(1).size());
    }
    @Test void editsReturnToUnpublishedAndNeedNewConsent() {
        long id=reviews.save(body(),"admin");action(id,"publish");Map<String,Object> edit=new HashMap<>(reviews.list().get(0));
        edit.put("content","客户确认后的原文");edit.put("authorization_confirmed",false);assertThrows(ServiceException.class,()->reviews.save(edit,"admin"));
        edit.put("authorization_confirmed",true);reviews.save(edit,"admin");assertTrue(reviews.published(1).isEmpty());action(id,"publish");assertEquals("客户确认后的原文",reviews.published(1).get(0).get("content"));
    }
    @Test void staleActionsCannotUndoWithdrawal() {
        long id=reviews.save(body(),"admin");Map<String,Object> stale=map("action","publish","reason","审核完毕","revision",1);
        action(id,"withdraw");assertThrows(ServiceException.class,()->reviews.action(id,stale,"second-admin"));assertTrue(reviews.published(1).isEmpty());
    }
    @Test void unlistedActivityNeverLeaksTestimonials() {
        Map<String,Object> b=body();b.put("activity_id",2);long draft=reviews.save(b,"admin");assertThrows(ServiceException.class,()->action(draft,"publish"));
        long id=reviews.save(body(),"admin");action(id,"publish");db.jdbc.update("update fy_activity set status='1' where activity_id=1");assertTrue(reviews.published(1).isEmpty());
    }
}
