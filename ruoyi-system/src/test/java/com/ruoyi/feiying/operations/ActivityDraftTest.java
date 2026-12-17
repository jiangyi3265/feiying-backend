package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.*;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.service.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;

/** Real draft SQL and transaction rollback; published content adapters use the same H2 connection. */
class ActivityDraftTest {
    RegressionDatabase db;
    ObjectMapper json=new ObjectMapper();
    FyActivityMapper mapper;
    IFyActivityService activities;
    IFyActivityItineraryService days;
    IFyActivityGuaranteeService guarantees;
    ActivityDraftService service;
    @BeforeEach void setup() throws Exception {
        db=new RegressionDatabase();
        String migration=Files.readString(Path.of("../sql/feiying_migration_20261004_activity_draft.sql"));
        db.jdbc.execute(migration); db.jdbc.execute(migration); // Repeatable additive migration.
        db.schema("create table live_activity(id bigint primary key, body clob)",
            "create table fy_activity_itinerary(activity_id bigint, body clob)",
            "create table fy_activity_guarantee(activity_id bigint, body clob)");
        mapper=mock(FyActivityMapper.class); activities=mock(IFyActivityService.class);
        days=mock(IFyActivityItineraryService.class); guarantees=mock(IFyActivityGuaranteeService.class);
        when(mapper.deleteItinerariesForActivity(anyLong())).thenAnswer(call->
            db.jdbc.update("delete from fy_activity_itinerary where activity_id=?",(Long)call.getArgument(0)));
        when(mapper.deleteGuaranteesForActivity(anyLong())).thenAnswer(call->
            db.jdbc.update("delete from fy_activity_guarantee where activity_id=?",(Long)call.getArgument(0)));
        when(mapper.selectFyActivityForUpdate(anyLong())).thenAnswer(call->{
            List<String> rows=db.jdbc.queryForList("select body from live_activity where id=? for update",String.class,(Long)call.getArgument(0));
            return rows.isEmpty()?null:json.readValue(rows.get(0),FyActivity.class);
        });
        when(activities.insertFyActivity(any())).thenAnswer(call->{
            FyActivity a=call.getArgument(0); a.setActivityId(100L);
            db.jdbc.update("insert into live_activity(id,body) values(?,?)",100L,json.writeValueAsString(a)); return 1;
        });
        when(activities.updateFyActivity(any())).thenAnswer(call->{
            FyActivity a=call.getArgument(0);
            db.jdbc.update("update live_activity set body=? where id=?",json.writeValueAsString(a),a.getActivityId()); return 1;
        });
        when(activities.updateActivityContent(any())).thenAnswer(call->{
            FyActivity patch=call.getArgument(0);
            new BusinessValidator().validate(patch,false);
            ObjectNode live=json.valueToTree(mapper.selectFyActivityForUpdate(patch.getActivityId()));
            JsonNode values=json.valueToTree(patch);
            values.fields().forEachRemaining(field->{
                if(!field.getValue().isNull()) live.set(field.getKey(),field.getValue());
            });
            return db.jdbc.update("update live_activity set body=? where id=?",live.toString(),patch.getActivityId());
        });
        when(days.selectFyActivityItineraryList(any())).thenAnswer(call->{
            FyActivityItinerary filter=call.getArgument(0);
            List<FyActivityItinerary> result=new ArrayList<>();
            for(String body:db.jdbc.queryForList("select body from fy_activity_itinerary where activity_id=?",String.class,filter.getActivityId())) result.add(json.readValue(body,FyActivityItinerary.class));
            return result;
        });
        when(guarantees.selectFyActivityGuaranteeList(any())).thenReturn(Collections.emptyList());
        when(days.insertFyActivityItinerary(any())).thenAnswer(call->{
            FyActivityItinerary a=call.getArgument(0); db.jdbc.update("insert into fy_activity_itinerary values(?,?)",a.getActivityId(),json.writeValueAsString(a)); return 1;
        });
        when(guarantees.insertFyActivityGuarantee(any())).thenAnswer(call->{
            FyActivityGuarantee a=call.getArgument(0);
            if(a.getTitle()==null||a.getTitle().isBlank()) throw new ServiceException("保障名称不能为空");
            db.jdbc.update("insert into fy_activity_guarantee values(?,?)",a.getActivityId(),json.writeValueAsString(a)); return 1;
        });
        service=db.transactional(new ActivityDraftService(db.jdbc,json,mapper,activities,days,guarantees));
    }
    ObjectNode draft(String title) {
        ObjectNode input=json.createObjectNode(); input.put("id",UUID.randomUUID().toString()); input.put("version",0); input.putNull("activityId"); input.put("baseRevision","");
        ObjectNode content=input.putObject("content"); content.putObject("activity").put("title",title).put("category","重越野");
        content.putArray("itineraries"); content.putArray("guarantees"); return input;
    }
    Map<String,Object> publish(ObjectNode input) { return service.publish(input.path("id").asText(),7,1,true,true,true); }
    @Test void oversizedDayLabelRemainsInDraftAndFailsBeforeAnyPublicWrite() {
        ObjectNode input=draft("天数标记校验");
        ArrayNode rows=(ArrayNode)input.path("content").path("itineraries");
        rows.addObject().put("dayLabel","D1").put("title","第一天路线");
        rows.addObject().put("dayLabel","路线名称".repeat(6)).put("title","第二天路线");
        service.save(input,7);
        ServiceException error=assertThrows(ServiceException.class,()->publish(input));
        assertEquals("第2天的天数标记最多20字（当前24字），请将路线名称填写到当天标题；草稿已保存",error.getMessage());
        verifyNoInteractions(activities);
        assertEquals(input.path("content"),service.get(input.path("id").asText(),7).get("content"));
        assertEquals("DRAFT",service.get(input.path("id").asText(),7).get("state"));
    }
    @Test void dayLabelAcceptsTwentyUnicodeCharacters() {
        ObjectNode input=draft("天数标记边界");
        ((ArrayNode)input.path("content").path("itineraries")).addObject().put("dayLabel","😀".repeat(20)).put("title","当天路线");
        service.save(input,7);assertEquals("PUBLISHED",publish(input).get("state"));
    }
    @Test void dayLabelRejectsTwentyOneUnicodeCharacters() {
        ObjectNode input=draft("天数标记边界");
        ((ArrayNode)input.path("content").path("itineraries")).addObject().put("dayLabel","😀".repeat(21)).put("title","当天路线");
        service.save(input,7);assertTrue(assertThrows(ServiceException.class,()->publish(input)).getMessage().contains("当前21字"));
        verifyNoInteractions(activities);
    }
    @Test void contractOnlyDraftPublishesWithoutResubmittingLockedPricesAndRequiresPermission() throws Exception {
        FyActivity a=new FyActivity();a.setActivityId(10L);a.setTitle("合同文案测试");a.setCategory("重越野");a.setStatus("0");
        db.jdbc.update("insert into live_activity values(?,?)",10,json.writeValueAsString(a));
        ObjectNode input=draft(a.getTitle());input.put("activityId",10);input.put("baseRevision",service.editor(10).get("baseRevision").toString());
        ObjectNode booking=((ObjectNode)input.path("content")).putObject("booking");booking.put("contractOnly",true);
        booking.putObject("values").put("id",9).put("version",3).put("contract_text","修改后的补充说明\n第二行");
        service.save(input,7);
        assertEquals(input.path("content"),service.get(input.path("id").asText(),7).get("content"));
        verify(activities,never()).updateFyActivity(any());
        assertThrows(ServiceException.class,()->service.publish(input.path("id").asText(),7,1,true,true,false));
        assertEquals("DRAFT",service.get(input.path("id").asText(),7).get("state"));
        publish(input);
        org.mockito.ArgumentCaptor<FyActivity> capture=org.mockito.ArgumentCaptor.forClass(FyActivity.class);verify(activities).updateFyActivity(capture.capture());
        Map<String,Object> values=capture.getValue().getBookingTrip();
        assertEquals("CONTRACT_TEXT",values.get("update_scope"));assertEquals("修改后的补充说明\n第二行",values.get("contract_text"));
        assertEquals(Set.of("id","version","contract_text","update_scope"),values.keySet());
    }
    @Test void bookedTripLocationDraftPublishesOnlyWithTripPermission() throws Exception {
        FyActivity route=new FyActivity();route.setActivityId(10L);route.setTitle("位置测试");route.setCategory("重越野");route.setStatus("0");
        db.jdbc.update("insert into live_activity values(?,?)",10,json.writeValueAsString(route));
        ObjectNode input=draft(route.getTitle());input.put("activityId",10);input.put("baseRevision",service.editor(10).get("baseRevision").toString());
        ObjectNode booking=((ObjectNode)input.path("content")).putObject("booking").put("gatherOnly",true);
        booking.putObject("values").put("id",9).put("version",3).put("gather_name","东门").put("gather_address","酒店").put("gather_lng",117.2).put("gather_lat",42.5);
        service.save(input,7);
        assertThrows(ServiceException.class,()->service.publish(input.path("id").asText(),7,1,true,true,false));
        publish(input);
        org.mockito.ArgumentCaptor<FyActivity> capture=org.mockito.ArgumentCaptor.forClass(FyActivity.class);
        verify(activities).updateFyActivity(capture.capture());
        Map<String,Object> trip=capture.getValue().getBookingTrip();
        assertEquals("GATHER_LOCATION",trip.get("update_scope"));
        assertEquals(Set.of("id","version","update_scope","gather_name","gather_address","gather_lng","gather_lat"),trip.keySet());
    }
    @Test void incompleteDraftSurvivesNewServiceAndNeverChangesLiveData() {
        ObjectNode input=draft(""); ObjectNode booking=((ObjectNode)input.path("content")).putObject("booking");
        booking.put("coordinatePaste","109.46,19.73"); booking.putObject("values").put("gather_lng","109.46,19.73");
        service.save(input,7);
        ActivityDraftService reopened=db.transactional(new ActivityDraftService(db.jdbc,json,mapper,activities,days,guarantees));
        assertEquals(input.path("content"),reopened.get(input.path("id").asText(),7).get("content"));
        assertEquals(1,reopened.list(7).size()); assertEquals(0,reopened.list(8).size());
        assertEquals(0,db.store.count("select count(*) from live_activity")); verifyNoInteractions(activities);
        assertThrows(ServiceException.class,()->publish(input));
        assertEquals("DRAFT",service.get(input.path("id").asText(),7).get("state"));
    }
    @Test void explicitPublishIsIdempotentAndDraftLeavesInbox() {
        ObjectNode input=draft("新行程"); service.save(input,7);
        assertEquals(100L,((Number)publish(input).get("activityId")).longValue());
        assertEquals(100L,((Number)publish(input).get("activityId")).longValue());
        assertEquals(100L,((Number)service.publish(input.path("id").asText(),7,1,true,false,false).get("activityId")).longValue());
        assertEquals(1,db.store.count("select count(*) from live_activity"));
        assertEquals(0,service.list(7).size()); verify(activities,times(1)).insertFyActivity(any());
    }
    @Test void createResponseAndUpdateResponseCanBeRetriedWithoutDuplication() {
        ObjectNode input=draft("草稿一"); assertEquals(1L,service.save(input,7).get("version"));
        assertEquals(1L,service.save(input,7).get("version"));
        input.put("version",1); ((ObjectNode)input.path("content").path("activity")).put("title","草稿二");
        assertEquals(2L,service.save(input,7).get("version"));
        assertEquals(2L,service.save(input,7).get("version"));
        assertEquals(1,service.list(7).size());
    }
    @Test void staleSaveAndStalePublishCannotOverwriteNewerDraft() {
        ObjectNode input=draft("旧草稿"); service.save(input,7); input.put("version",1);
        ObjectNode other=input.deepCopy(); ((ObjectNode)other.path("content").path("activity")).put("title","另一窗口保存"); service.save(other,7);
        ((ObjectNode)input.path("content").path("activity")).put("title","本窗口过期修改");
        assertThrows(ServiceException.class,()->service.save(input,7));
        assertThrows(ServiceException.class,()->publish(input));
        assertEquals("另一窗口保存",service.get(input.path("id").asText(),7).get("title"));
    }
    @Test void ownerAndPermissionsAreEnforcedForAllMutations() {
        ObjectNode input=draft("私有草稿"); service.save(input,7); String id=input.path("id").asText();
        assertThrows(ServiceException.class,()->service.get(id,8));
        assertThrows(ServiceException.class,()->service.save(input,8));
        assertThrows(ServiceException.class,()->service.delete(id,8,1));
        assertThrows(ServiceException.class,()->service.publish(id,8,1,true,true,true));
        assertThrows(ServiceException.class,()->service.publish(id,7,1,false,true,true));
        assertEquals(1,service.list(7).size()); verifyNoInteractions(activities);
    }
    @Test void failureAfterActivityAndItineraryWritesRollsBackAllButKeepsSavedDraft() {
        ObjectNode input=draft("需要补全保障");
        ((ArrayNode)input.path("content").path("itineraries")).addObject().put("title","第一天");
        ((ArrayNode)input.path("content").path("guarantees")).addObject().put("title","");
        service.save(input,7); assertThrows(ServiceException.class,()->publish(input));
        assertEquals(0,db.store.count("select count(*) from live_activity"));
        assertEquals(0,db.store.count("select count(*) from fy_activity_itinerary"));
        assertEquals("DRAFT",service.get(input.path("id").asText(),7).get("state"));
        assertEquals(input.path("content"),service.get(input.path("id").asText(),7).get("content"));
    }
    @Test void itineraryAndGuaranteeStageThenPublishTogether() {
        ObjectNode input=draft("完整行程");
        ((ArrayNode)input.path("content").path("itineraries")).addObject().put("title","第一天");
        ((ArrayNode)input.path("content").path("guarantees")).addObject().put("title","保障说明");
        service.save(input,7); assertEquals(0,db.store.count("select count(*) from fy_activity_itinerary"));
        publish(input); assertEquals(1,db.store.count("select count(*) from fy_activity_itinerary"));
        assertEquals(1,db.store.count("select count(*) from fy_activity_guarantee"));
    }
    @Test void existingLiveContentStaysUnchangedAndConcurrentPublishIsDetected() throws Exception {
        FyActivity a=new FyActivity(); a.setActivityId(10L); a.setTitle("已发布的旧内容"); a.setCategory("重越野"); a.setStatus("0");
        db.jdbc.update("insert into live_activity values(?,?)",10,json.writeValueAsString(a));
        Map<String,Object> editor=service.editor(10);
        ObjectNode input=draft("修改后的内容"); input.put("activityId",10); input.put("baseRevision",editor.get("baseRevision").toString());
        service.save(input,7);
        assertEquals("已发布的旧内容",mapper.selectFyActivityForUpdate(10L).getTitle());
        a.setTitle("别人刚发布的内容"); db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(a));
        assertThrows(ServiceException.class,()->publish(input));
        assertEquals("别人刚发布的内容",mapper.selectFyActivityForUpdate(10L).getTitle());
        assertEquals(1,service.list(7).size());
    }
    @Test void invalidCoordinatesCannotPublishButRemainSaved() {
        ObjectNode input=draft("错误坐标草稿"); ((ObjectNode)input.path("content")).putObject("booking").put("coordinatePaste","109.46,19.73").putObject("values");
        service.save(input,7); assertThrows(ServiceException.class,()->publish(input));
        assertEquals(1,service.list(7).size()); verifyNoInteractions(activities);
    }

    ObjectNode existingDraft() throws Exception {
        FyActivity a=new FyActivity();a.setActivityId(10L);a.setTitle("原路线");a.setCategory("重越野");a.setImage("/old.jpg");a.setOrderNum(0);a.setStatus("0");
        db.jdbc.update("insert into live_activity values(?,?)",10,json.writeValueAsString(a));
        Map<String,Object> editor=service.editor(10);ObjectNode input=draft("原路线");input.put("activityId",10);input.put("baseRevision",editor.get("baseRevision").toString());
        ObjectNode content=((ObjectNode)editor.get("content")).deepCopy();content.set("activityBaseline",content.path("activity").deepCopy());input.set("content",content);return input;
    }
    void changeLive(String title,String image) throws Exception {
        FyActivity a=mapper.selectFyActivityForUpdate(10L);if(title!=null)a.setTitle(title);if(image!=null)a.setImage(image);
        db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(a));
    }
    @Test void contentPublicationPreservesConflictingBookingAndOtherPendingEdits() throws Exception {
        ObjectNode input=existingDraft();
        String id=input.path("id").asText();
        ObjectNode content=(ObjectNode)input.path("content");
        ObjectNode desired=(ObjectNode)content.path("activity");
        desired.put("title","新图文标题").put("image","/profile/upload/cover.jpg").put("scheduleText","新团期计划")
            .put("price",1880).put("capacity",50).put("gatherPlace","新集合点").put("status","1");
        ObjectNode booking=content.putObject("booking");
        booking.putObject("values").put("start_at","2026-12-05 09:00:00");
        ((ArrayNode)content.path("itineraries")).addObject().put("title","新行程说明");
        service.save(input,7);
        Map<String,Object> result=service.publishContent(id,7,1);
        assertEquals("DRAFT",result.get("state")); assertEquals(2L,result.get("version"));
        assertEquals(result.get("baseRevision"),service.editor(10).get("baseRevision"));
        JsonNode retained=(JsonNode)result.get("content");
        assertEquals(booking,retained.path("booking"));
        for(String field:List.of("scheduleText","price","capacity","gatherPlace","status"))
            assertEquals(desired.path(field),retained.path("activity").path(field),field);
        JsonNode live=((JsonNode)service.editor(10).get("content")).path("activity");
        assertEquals(live,retained.path("activityBaseline")); assertEquals("新图文标题",live.path("title").asText());
        assertEquals("/profile/upload/cover.jpg",live.path("image").asText()); assertEquals("0",live.path("status").asText());
        for(String field:List.of("scheduleText","price","capacity","gatherPlace")) assertTrue(live.path(field).isNull(),field);
        assertEquals("新行程说明",retained.path("itineraries").get(0).path("title").asText());
        assertEquals(2L,service.publishContent(id,7,1).get("version"));
        verify(activities,times(1)).updateActivityContent(any()); verify(activities,never()).updateFyActivity(any());
        input.set("content",retained.deepCopy()); ((ObjectNode)input.path("content")).putNull("booking");
        input.put("version",2).put("baseRevision",result.get("baseRevision").toString());
        assertEquals(3L,service.save(input,7).get("version"));
        assertThrows(ServiceException.class,()->service.publishContent(id,7,1));
    }

    @Test void contentOnlyDraftCompletesWithoutReapplyingOldSignupCounters() throws Exception {
        ObjectNode input=existingDraft();
        String id=input.path("id").asText();
        ObjectNode desired=(ObjectNode)input.path("content").path("activity");
        desired.put("riskNotice","新的活动说明");
        service.save(input,7);
        FyActivity live=mapper.selectFyActivityForUpdate(10L); live.setCapacity(42);
        db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(live));
        Map<String,Object> result=service.publishContent(id,7,1);
        assertEquals("PUBLISHED",result.get("state")); assertTrue(service.list(7).isEmpty());
        assertEquals(42,mapper.selectFyActivityForUpdate(10L).getCapacity().intValue());
        assertEquals("新的活动说明",mapper.selectFyActivityForUpdate(10L).getRiskNotice());
        assertEquals(2L,service.publishContent(id,7,1).get("version"));
        verify(activities,times(1)).updateActivityContent(any()); verify(activities,never()).updateFyActivity(any());
    }

    @Test void forecastEditAloneRemainsInDraftAndCanBePublishedLater() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ObjectNode desired=(ObjectNode)input.path("content").path("activity");
        desired.put("title","新标题").put("scheduleText","2026年12月12日-2026年12月12日");
        service.save(input,7);
        Map<String,Object> partial=service.publishContent(id,7,1);
        assertEquals("DRAFT",partial.get("state")); assertNull(mapper.selectFyActivityForUpdate(10L).getScheduleText());
        Map<String,Object> full=service.publish(id,7,2,false,true,true);
        assertEquals("PUBLISHED",full.get("state")); assertFalse(full.containsKey("publishedContentVersion"));
        assertEquals(full,service.publish(id,7,2,false,true,true));
        assertEquals(desired.path("scheduleText").asText(),mapper.selectFyActivityForUpdate(10L).getScheduleText());
    }

    @Test void photoAndCopyCanPublishAfterAnotherEditorChangesTheScheduleAndCover() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ((ObjectNode)input.path("content").path("activity")).put("title","活动新文案");
        ((ArrayNode)input.path("content").path("itineraries")).addObject().put("title","新的第一天");
        service.save(input,7);
        FyActivity other=mapper.selectFyActivityForUpdate(10L);
        other.setScheduleText("2026年12月19日");other.setImage("/profile/upload/other.jpg");
        db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(other));
        Map<String,Object> result=service.publishContent(id,7,1);
        assertEquals("PUBLISHED",result.get("state"));
        FyActivity live=mapper.selectFyActivityForUpdate(10L);
        assertEquals("活动新文案",live.getTitle());assertEquals(other.getScheduleText(),live.getScheduleText());
        assertEquals(other.getImage(),live.getImage());
        assertEquals(1,db.store.count("select count(*) from fy_activity_itinerary"));
        assertThrows(ServiceException.class,()->service.publish(id,7,2,false,true,true));
        verify(activities,never()).updateFyActivity(any());
    }

    @Test void contentPublishRetainsConcurrentlyChangedChildSectionsAndRejectsConflictingChildEdits() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ((ObjectNode)input.path("content").path("activity")).put("riskNotice","草稿说明");
        service.save(input,7);
        db.jdbc.update("insert into fy_activity_itinerary values(?,?)",10,"{\"title\":\"别人刚发布的行程\"}");
        assertEquals("PUBLISHED",service.publishContent(id,7,1).get("state"));
        ObjectNode second=draft("原路线"); second.put("activityId",10);
        Map<String,Object> editor=service.editor(10);
        second.put("baseRevision",editor.get("baseRevision").toString());
        ObjectNode content=((ObjectNode)editor.get("content")).deepCopy();
        content.set("activityBaseline",content.path("activity").deepCopy());
        assertEquals("别人刚发布的行程",content.path("itineraries").get(0).path("title").asText());
        ((ObjectNode)content.path("itineraries").get(0)).put("title","我的行程修改");
        second.set("content",content);service.save(second,7);
        db.jdbc.update("update fy_activity_itinerary set body=? where activity_id=10","{\"title\":\"同时修改的同一行程\"}");
        assertThrows(ServiceException.class,()->service.publishContent(second.path("id").asText(),7,1));
        assertEquals("同时修改的同一行程",((JsonNode)service.editor(10).get("content")).path("itineraries").get(0).path("title").asText());
        assertEquals(content,service.get(second.path("id").asText(),7).get("content"));
    }

    @Test void retainedScheduleConflictRequiresReviewBeforeFullPublish() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ObjectNode desired=(ObjectNode)input.path("content").path("activity");
        desired.put("title","新介绍").put("scheduleText","草稿的日期");
        service.save(input,7);
        FyActivity other=mapper.selectFyActivityForUpdate(10L); other.setScheduleText("另一位管理员的日期");
        db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(other));
        Map<String,Object> result=service.publishContent(id,7,1);
        assertEquals("DRAFT",result.get("state"));
        assertEquals("新介绍",mapper.selectFyActivityForUpdate(10L).getTitle());
        assertEquals("另一位管理员的日期",mapper.selectFyActivityForUpdate(10L).getScheduleText());
        assertEquals("草稿的日期",((JsonNode)result.get("content")).path("activity").path("scheduleText").asText());
        assertThrows(ServiceException.class,()->service.publish(id,7,2,false,true,true));
        Map<String,Object> compared=service.compare(id,7,2);
        JsonNode change=((ArrayNode)compared.get("changes")).get(0);
        assertEquals("scheduleText",change.path("field").asText());assertEquals("conflict",change.path("mode").asText());
        ObjectNode resolve=json.createObjectNode().put("version",2).put("latestRevision",(String)compared.get("latestRevision"));
        resolve.putObject("choices").put("scheduleText","live");
        service.reconcile(id,7,resolve); service.publish(id,7,3,false,true,true);
        assertEquals("另一位管理员的日期",mapper.selectFyActivityForUpdate(10L).getScheduleText());
    }

    @Test void retainedPriceConflictAlsoRequiresReviewEvenThoughAutomaticFieldsAreOutsideTheRevision() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ((ObjectNode)input.path("content").path("activity")).put("price",1880).put("title","新的文案");
        service.save(input,7);
        FyActivity other=mapper.selectFyActivityForUpdate(10L); other.setPrice(new java.math.BigDecimal("1580.00"));
        db.jdbc.update("update live_activity set body=? where id=10",json.writeValueAsString(other));
        assertEquals("DRAFT",service.publishContent(id,7,1).get("state"));
        assertThrows(ServiceException.class,()->service.publish(id,7,2,false,true,true));
        assertEquals(1580,mapper.selectFyActivityForUpdate(10L).getPrice().intValue());
        assertEquals(1880,((JsonNode)service.get(id,7).get("content")).path("activity").path("price").asInt());
    }

    @Test void concurrentContentRequestsForOneSavedVersionWriteOnceAndReturnTheSameReceipt() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ((ObjectNode)input.path("content").path("activity")).put("title","重复点击");
        service.save(input,7);
        ExecutorService threads=Executors.newFixedThreadPool(2);
        CountDownLatch start=new CountDownLatch(1);
        Callable<Map<String,Object>> publish=()->{start.await();return service.publishContent(id,7,1);};
        try {
            Future<Map<String,Object>> first=threads.submit(publish);
            Future<Map<String,Object>> second=threads.submit(publish);
            start.countDown();
            Map<String,Object> result=first.get(10,TimeUnit.SECONDS);
            assertEquals(result,second.get(10,TimeUnit.SECONDS));
            assertEquals(1L,result.get("publishedContentVersion"));
            verify(activities,times(1)).updateActivityContent(any());
        } finally { threads.shutdownNow(); }
    }

    @Test void contentPublicationRetainsDraftOnOwnerVersionOrLiveConflict() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ((ObjectNode)input.path("content").path("activity")).put("title","新文案");
        ((ObjectNode)input.path("content")).put("_publishedContentVersion",0);
        service.save(input,7);
        assertThrows(ServiceException.class,()->service.publishContent(id,9,1));
        assertThrows(ServiceException.class,()->service.publishContent(id,7,0));
        changeLive("另一位管理员修改过",null);
        assertThrows(ServiceException.class,()->service.publishContent(id,7,1));
        assertEquals("DRAFT",service.get(id,7).get("state"));
        assertEquals("另一位管理员修改过",mapper.selectFyActivityForUpdate(10L).getTitle());
        ObjectNode added=draft("新活动"); service.save(added,7);
        assertThrows(ServiceException.class,()->service.publishContent(added.path("id").asText(),7,1));
        service.unpublish(10);
        assertThrows(ServiceException.class,()->service.publishContent(id,7,1));
        verify(activities,never()).updateActivityContent(any());
    }

    @Test void invalidContentRollsBackEditorialPatchAndRetainsSavedTripDraft() throws Exception {
        ObjectNode input=existingDraft(); String id=input.path("id").asText();
        ObjectNode content=(ObjectNode)input.path("content");
        ((ObjectNode)content.path("activity")).put("title","新标题");
        content.putObject("booking").putObject("values").put("capacity",50);
        ((ArrayNode)content.path("guarantees")).addObject().put("title","");
        service.save(input,7);
        assertThrows(ServiceException.class,()->service.publishContent(id,7,1));
        assertEquals("原路线",mapper.selectFyActivityForUpdate(10L).getTitle());
        assertEquals(content,service.get(id,7).get("content")); assertEquals(1L,service.get(id,7).get("version"));
        verify(activities,never()).updateFyActivity(any());
    }
    ObjectNode resolution(ObjectNode input,Map<String,Object> comparison) {
        ObjectNode body=json.createObjectNode().put("version",1).put("latestRevision",comparison.get("latestRevision").toString());body.putObject("choices");return body;
    }
    @Test void reconcileKeepsIndependentEditsAndOnlyUpdatesDraftUntilExplicitPublication() throws Exception {
        ObjectNode input=existingDraft();((ObjectNode)input.path("content").path("activity")).put("orderNum",1);service.save(input,7);
        changeLive("同事的新标题",null);
        Map<String,Object> compared=service.compare(input.path("id").asText(),7,1);
        for(JsonNode c:(ArrayNode)compared.get("changes"))assertNotEquals("conflict",c.path("mode").asText());
        Map<String,Object> saved=service.reconcile(input.path("id").asText(),7,resolution(input,compared));
        assertEquals(2L,saved.get("version"));assertEquals("DRAFT",saved.get("state"));
        assertEquals("同事的新标题",((JsonNode)saved.get("content")).path("activity").path("title").asText());
        assertEquals(1,((JsonNode)saved.get("content")).path("activity").path("orderNum").asInt());
        assertEquals(0,mapper.selectFyActivityForUpdate(10L).getOrderNum());verifyNoInteractions(activities);
        service.publish(input.path("id").asText(),7,2,true,true,true);
        assertEquals("同事的新标题",mapper.selectFyActivityForUpdate(10L).getTitle());assertEquals(1,mapper.selectFyActivityForUpdate(10L).getOrderNum());
    }
    @Test void conflictingCoverRequiresChoiceAndBothChoicesAreHonored() throws Exception {
        ObjectNode input=existingDraft();((ObjectNode)input.path("content").path("activity")).put("image","/draft.jpg");service.save(input,7);changeLive(null,"/live.jpg");
        Map<String,Object> compared=service.compare(input.path("id").asText(),7,1);ObjectNode body=resolution(input,compared);
        ObjectNode missingChoice=body;
        assertThrows(ServiceException.class,()->service.reconcile(input.path("id").asText(),7,missingChoice));assertEquals(1L,service.get(input.path("id").asText(),7).get("version"));
        ((ObjectNode)body.path("choices")).put("image","live");Map<String,Object> saved=service.reconcile(input.path("id").asText(),7,body);
        assertEquals("/live.jpg",((JsonNode)saved.get("content")).path("activity").path("image").asText());
        // A separate draft can explicitly retain its own image without touching production.
        input.put("id",UUID.randomUUID().toString());service.save(input,7);compared=service.compare(input.path("id").asText(),7,1);body=resolution(input,compared);((ObjectNode)body.path("choices")).put("image","draft");
        saved=service.reconcile(input.path("id").asText(),7,body);assertEquals("/draft.jpg",((JsonNode)saved.get("content")).path("activity").path("image").asText());assertEquals("/live.jpg",mapper.selectFyActivityForUpdate(10L).getImage());
    }
    @Test void rebaseRaceOwnerAndStaleDraftCannotOverwriteAnything() throws Exception {
        ObjectNode input=existingDraft();service.save(input,7);String id=input.path("id").asText();Map<String,Object> compared=service.compare(id,7,1);ObjectNode body=resolution(input,compared);
        assertThrows(ServiceException.class,()->service.compare(id,8,1));assertThrows(ServiceException.class,()->service.reconcile(id,8,body));
        changeLive("核对期间又改了",null);assertThrows(ServiceException.class,()->service.reconcile(id,7,body));assertEquals(1L,service.get(id,7).get("version"));
        input.put("version",1);((ObjectNode)input.path("content").path("activity")).put("remark","另一个窗口保存");service.save(input,7);
        assertThrows(ServiceException.class,()->service.compare(id,7,1));assertThrows(ServiceException.class,()->service.reconcile(id,7,body));verifyNoInteractions(activities);
    }
    @Test void childDifferencesAndOfflineActivityMustBeExplicitlyReviewed() throws Exception {
        ObjectNode input=existingDraft();((ArrayNode)input.path("content").path("itineraries")).addObject().put("title","草稿行程");service.save(input,7);
        service.unpublish(10);Map<String,Object> compared=service.compare(input.path("id").asText(),7,1);ObjectNode body=resolution(input,compared);
        assertTrue(compared.get("changes").toString().contains("itineraries"));assertTrue(compared.get("changes").toString().contains("status"));
        assertThrows(ServiceException.class,()->service.reconcile(input.path("id").asText(),7,body));
        ((ObjectNode)body.path("choices")).put("status","draft").put("itineraries","draft");
        service.reconcile(input.path("id").asText(),7,body);assertEquals("1",mapper.selectFyActivityForUpdate(10L).getStatus());
    }
    @Test void deletingDraftDoesNotDeletePublishedActivity() {
        ObjectNode input=draft("草稿"); service.save(input,7);
        service.delete(input.path("id").asText(),7,1);
        assertEquals(0,service.list(7).size()); verifyNoInteractions(activities);
    }
}
