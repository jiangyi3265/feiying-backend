package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.mapper.*;
import com.ruoyi.feiying.service.ActivityDraftService;
import com.ruoyi.feiying.service.BusinessValidator;
import com.ruoyi.feiying.service.impl.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

/** Exercise the production mappers, activity services and their transaction-scoped MyBatis cache. */
class ActivityContentPersistenceTest {
    private final ObjectMapper json=new ObjectMapper();
    private RegressionDatabase db;
    private ActivityDraftService drafts;
    private OperationsService bookingOperations;

    @BeforeEach void setup() throws Exception {
        db=new RegressionDatabase();
        db.jdbc.execute(Files.readString(Path.of("../sql/feiying_migration_20261004_activity_draft.sql")));
        String audit=",create_by varchar,create_time timestamp,update_by varchar,update_time timestamp";
        db.schema("create table fy_activity(activity_id bigint primary key,title varchar,image varchar,gallery_images varchar,"
                +"video varchar,category varchar,date_text varchar,schedule_text varchar,duration_text varchar,location varchar,"
                +"gather_place varchar,end_place varchar,waypoints varchar,route_text varchar,price decimal(12,2),rating decimal(8,2),"
                +"comment_count int,recruit_status varchar,joined int,capacity int,is_featured varchar,intro varchar,intro_blocks varchar,"
                +"vehicle_requirements_blocks varchar,logistics_services_blocks varchar,fee_includes_blocks varchar,fee_excludes_blocks varchar,"
                +"official_article_url varchar,guide_qr_image varchar,risk_notice varchar,order_num int,status varchar,del_flag varchar,remark varchar"+audit+")",
            "create table fy_activity_itinerary(itinerary_id bigint primary key,activity_id bigint,day_label varchar,title varchar,"
                +"description varchar,description_blocks varchar,order_num int"+audit+")",
            "create table fy_activity_guarantee(guarantee_id bigint primary key,activity_id bigint,icon varchar,title varchar,"
                +"description varchar,full_description varchar,order_num int"+audit+")",
            "create table fy_trip(id bigint primary key,activity_id bigint,start_at timestamp,drive_cents int)");
        db.jdbc.update("insert into fy_activity(activity_id,title,category,status,del_flag) values(10,'路线','自驾','0','0')");
        db.jdbc.update("insert into fy_trip values(1,10,'2026-12-05 09:00:00',13800)");
        db.jdbc.update("insert into fy_activity_itinerary(itinerary_id,activity_id,title) values(1,10,'原行程')");
        db.jdbc.update("insert into fy_activity_guarantee(guarantee_id,activity_id,title) values(1,10,'原保障')");
        SqlSessionFactoryBean factory=new SqlSessionFactoryBean();
        factory.setDataSource(db.source); factory.setTypeAliasesPackage("com.ruoyi.feiying.domain");
        factory.setMapperLocations(new ClassPathResource("mapper/feiying/FyActivityMapper.xml"),
            new ClassPathResource("mapper/feiying/FyActivityItineraryMapper.xml"),
            new ClassPathResource("mapper/feiying/FyActivityGuaranteeMapper.xml"));
        SqlSessionTemplate sql=new SqlSessionTemplate(factory.getObject());
        FyActivityMapper mapper=sql.getMapper(FyActivityMapper.class);
        FyActivityServiceImpl activities=new FyActivityServiceImpl();
        ReflectionTestUtils.setField(activities,"fyActivityMapper",mapper);
        ReflectionTestUtils.setField(activities,"businessValidator",new BusinessValidator());
        bookingOperations=mock(OperationsService.class);
        ReflectionTestUtils.setField(activities,"operationsService",bookingOperations);
        ReflectionTestUtils.setField(activities,"tripForecastService",new TripForecastService(db.store,bookingOperations));
        FyActivityItineraryServiceImpl days=new FyActivityItineraryServiceImpl();
        ReflectionTestUtils.setField(days,"fyActivityItineraryMapper",sql.getMapper(FyActivityItineraryMapper.class));
        FyActivityGuaranteeServiceImpl guarantees=new FyActivityGuaranteeServiceImpl();
        ReflectionTestUtils.setField(guarantees,"fyActivityGuaranteeMapper",sql.getMapper(FyActivityGuaranteeMapper.class));
        drafts=db.transactional(new ActivityDraftService(db.jdbc,json,mapper,activities,days,guarantees));
    }

    private ObjectNode existingDraft() {
        Map<String,Object> editor=drafts.editor(10);
        ObjectNode input=json.createObjectNode().put("id",UUID.randomUUID().toString()).put("version",0)
            .put("activityId",10).put("baseRevision",(String)editor.get("baseRevision"));
        ObjectNode content=((ObjectNode)editor.get("content")).deepCopy();
        content.set("activityBaseline",content.path("activity").deepCopy());
        input.set("content",content);
        return input;
    }

    @Test void clearingLastRowsProducesTheCommittedChildListsAndRevisionInRetainedDraft() {
        ObjectNode input=existingDraft(), content=(ObjectNode)input.path("content");
        content.putArray("itineraries");content.putArray("guarantees");
        content.putObject("booking").putObject("values").put("start_at","2026-12-05 09:00:00");
        drafts.save(input,7);
        Map<String,Object> result=drafts.publishContent(input.path("id").asText(),7,1);
        assertEquals("DRAFT",result.get("state"));
        assertEquals(0,db.store.count("select count(*) from fy_activity_itinerary"));
        assertEquals(0,db.store.count("select count(*) from fy_activity_guarantee"));
        JsonNode receipt=(JsonNode)result.get("content");
        assertEquals(0,receipt.path("itineraries").size());assertEquals(0,receipt.path("guarantees").size());
        assertEquals(drafts.editor(10).get("baseRevision"),result.get("baseRevision"));
        assertEquals(1,db.store.count("select count(*) from fy_trip where id=1 and drive_cents=13800"));
    }

    @Test void publishesPhotoOnTopOfNewLiveScheduleAndKeepsLegitimateTrips() {
        ObjectNode input=existingDraft();
        ((ObjectNode)input.path("content").path("activity")).put("image","/profile/upload/new.jpg");
        drafts.save(input,7);
        db.jdbc.update("update fy_activity set schedule_text='新的预告',price=1880.00 where activity_id=10");
        Map<String,Object> result=drafts.publishContent(input.path("id").asText(),7,1);
        assertEquals("PUBLISHED",result.get("state"));
        assertEquals(1,db.store.count("select count(*) from fy_activity where image='/profile/upload/new.jpg' and schedule_text='新的预告' and price=1880"));
        assertEquals(1,db.store.count("select count(*) from fy_trip"));
        assertEquals(1,db.store.count("select count(*) from fy_trip where id=1 and drive_cents=13800"));
    }

    @Test void fullTripPublishPreservesUneditedLegacyItineraryButRejectsChangesWithInvalidTitles() {
        when(bookingOperations.saveActivityTrip(eq(10L),anyMap(),anyString())).thenReturn(Map.of("id",1L));
        db.jdbc.update("update fy_activity_itinerary set title='',day_label=? where itinerary_id=1","原有长标记".repeat(5));
        for(int day=2;day<=101;day++)
            db.jdbc.update("insert into fy_activity_itinerary(itinerary_id,activity_id,title) values(?,10,'旧行程')",day);
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ObjectNode content=(ObjectNode)input.path("content");
        content.putObject("booking").putObject("values").put("id",1).put("drive_price",138).put("ride_price",168);
        drafts.save(input,7);
        assertEquals("PUBLISHED",drafts.publish(id,7,1,false,true,true).get("state"));
        verify(bookingOperations).saveActivityTrip(eq(10L),anyMap(),anyString());
        assertEquals(101,db.store.count("select count(*) from fy_activity_itinerary"));
        assertEquals(1,db.store.count("select count(*) from fy_activity_itinerary where itinerary_id=1 and title='' and day_label=?","原有长标记".repeat(5)));

        ObjectNode changed=existingDraft();
        ((ObjectNode)changed.path("content").path("itineraries").get(0)).put("description","编辑了此行程");
        drafts.save(changed,7); String changedId=changed.path("id").asText();
        ServiceException error=assertThrows(ServiceException.class,()->drafts.publish(changedId,7,1,false,true,true));
        assertTrue(error.getMessage().contains("天数标记"));
        assertEquals("DRAFT",drafts.get(changedId,7).get("state"));
    }
}
