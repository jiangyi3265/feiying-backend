package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import java.util.Arrays;
import static org.mockito.Mockito.*;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.mapper.FyStoryMapper;
import com.ruoyi.system.service.ISysDictTypeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.domain.vo.AppActivityVo;
import com.ruoyi.feiying.service.impl.FeiyingAppServiceImpl;

class ActivityTripSummaryTest {
    void inject(Object target,String name,Object value) throws Exception {Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);f.set(target,value);}
    @Test void homepageAndGatherExcludeClosedRoutesAndSwitchToNextBookablePeriod() throws Exception {
        db.schema("create table fy_operations_config(config_key varchar(100),config_value varchar(100))");
        db.store.update("insert into fy_operations_config values('discoverEnabled','true'),('activitiesEnabled','true')");
        trip(1,"FAILED",rules("武汉",30.6));trip(2,"OPEN",rules("武汉",30.6));trip(3,"COMPLETED",rules("武汉",30.6));
        db.store.update("update fy_trip set activity_id=8 where id=3");
        FyActivity open=new FyActivity();open.setActivityId(7L);open.setTitle("下一期路线");open.setIsFeatured("Y");
        FyActivity closed=new FyActivity();closed.setActivityId(8L);closed.setTitle("已结束路线");closed.setIsFeatured("Y");
        FyActivityMapper mapper=mock(FyActivityMapper.class);when(mapper.selectFyActivityList(any())).thenReturn(Arrays.asList(closed,open));
        DiscoveryContent content=mock(DiscoveryContent.class);when(content.published()).thenReturn(Arrays.asList(map("activity_id",8L,"kind","BANNER"),map("activity_id",7L,"kind","BANNER")));
        FeiyingAppServiceImpl service=new FeiyingAppServiceImpl();inject(service,"operationsStore",db.store);inject(service,"activityMapper",mapper);inject(service,"storyMapper",mock(FyStoryMapper.class));inject(service,"activityReputation",mock(ActivityReputation.class));inject(service,"discoveryContent",content);
        ISysDictTypeService dictionaries=mock(ISysDictTypeService.class);when(dictionaries.selectDictDataByType(anyString())).thenReturn(java.util.Collections.emptyList());inject(service,"dictTypeService",dictionaries);
        Map<String,Object> home=service.discover(null);
        List<AppActivityVo> rows=(List<AppActivityVo>)home.get("activities");assertEquals(1,rows.size());assertEquals(7L,rows.get(0).getActivityId());assertEquals("招募中",rows.get(0).getRecruitStatus());assertEquals(1,((List<?>)home.get("content")).size());
        List<AppActivityVo> gathering=(List<AppActivityVo>)service.gather(null,null).get("activities");assertEquals(1,gathering.size());assertEquals(7L,gathering.get(0).getActivityId());
        db.store.update("update fy_trip set deadline=? where id=2",now().minusMinutes(1));
        home=service.discover(null);assertTrue(((List<?>)home.get("activities")).isEmpty());assertNull(home.get("featured"));assertTrue(((List<?>)home.get("content")).isEmpty());
        assertTrue(((List<?>)service.gather(null,null).get("activities")).isEmpty());
        trip(4,"OPEN",rules("武汉",30.6));
        home=service.discover(null);assertEquals(1,((List<?>)home.get("activities")).size());assertNotNull(home.get("featured"));
        assertEquals(1,((List<?>)service.gather(null,null).get("activities")).size());
    }
    RegressionDatabase db;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_trip(id bigint primary key,activity_id bigint,status varchar(24),deadline timestamp,capacity int,drive_cents bigint,ride_cents bigint,rules_json varchar(4000),start_at timestamp,end_at timestamp)",
            "create table fy_trip_completion(trip_id bigint primary key,status varchar(24),create_time timestamp)",
            "create table fy_trip_booking(trip_id bigint,mode varchar(24),people int,status varchar(24))");
    }
    Map<String,Object> rules(String name,double lat){return map("quota_mode","SPLIT","drive_capacity",1,"ride_capacity",1,"gather_name",name,"gather_address",name+"停车场","gather_lat",lat,"gather_lng",91.1);}
    void trip(int id,String status,Map<String,Object> rules){db.store.update("insert into fy_trip values(?,7,?,?,2,10000,30000,?,?,?)",id,status,now().plusDays(1),json(rules),now().plusDays(2),now().plusDays(3));}
    AppActivityVo summary() throws Exception {
        FeiyingAppServiceImpl service=new FeiyingAppServiceImpl();Field f=service.getClass().getDeclaredField("operationsStore");f.setAccessible(true);f.set(service,db.store);
        Method method=service.getClass().getDeclaredMethod("withTripRules",AppActivityVo.class);method.setAccessible(true);
        AppActivityVo vo=new AppActivityVo();vo.setActivityId(7L);vo.setGatherPlace("旧路线名称");vo.setPrice(new BigDecimal("88.00"));vo.setRemaining(4);
        return (AppActivityVo)method.invoke(service,vo);
    }
    @Test void completedExpiredAndFullTripsCannotSupplyTheGatherPoint() throws Exception {
        trip(1,"COMPLETED",rules("北京",39.9));trip(2,"OPEN",rules("拉萨",29.65));trip(3,"OPEN",rules("成都",30.6));trip(4,"FORMED",rules("西安",34.2));
        db.store.update("update fy_trip set deadline=? where id=3",now().minusDays(1));
        db.store.update("insert into fy_trip_booking values(4,'RIDE',2,'PAID')");
        AppActivityVo vo=summary();assertEquals(29.65,vo.getGatherLat());assertEquals("拉萨",vo.getGatherPlace());assertEquals("拉萨停车场",vo.getGatherAddress());
    }
    @Test void differentBookableGatherPointsHaveNoArbitraryDefault() throws Exception {
        trip(1,"OPEN",rules("北京",39.9));trip(2,"OPEN",rules("拉萨",29.65));AppActivityVo vo=summary();
        assertNull(vo.getGatherLat());assertNull(vo.getGatherLng());assertEquals("",vo.getGatherPlace());
    }
    @Test void commonPointCanBeShownAcrossMultipleTrips() throws Exception {
        trip(1,"OPEN",rules("拉萨",29.65));trip(2,"FORMED",rules("拉萨",29.65));assertEquals(29.65,summary().getGatherLat());
    }
    @Test void soldOutDriveIsExcludedFromStartingPrice() throws Exception {
        trip(1,"OPEN",rules("拉萨",29.65));db.store.update("insert into fy_trip_booking values(1,'DRIVE',1,'UNPAID')");
        AppActivityVo vo=summary();assertEquals(new BigDecimal("300.00"),vo.getPrice());assertEquals(1,vo.getRemaining());
    }
    @Test void cancelledBookingsDoNotConsumeQuota() throws Exception {
        trip(1,"OPEN",rules("拉萨",29.65));db.store.update("insert into fy_trip_booking values(1,'DRIVE',1,'CANCELLED')");assertEquals(new BigDecimal("100.00"),summary().getPrice());
    }
    @Test void unpaidHoldDoesNotCountAsSuccessfulRegistrationAndCancellationReleasesIt() throws Exception {
        trip(1,"OPEN",rules("拉萨",29.65));
        db.store.update("insert into fy_trip_booking values(1,'DRIVE',1,'UNPAID')");
        AppActivityVo held=summary();assertEquals(0,held.getJoined());assertEquals(1,held.getRemaining());
        db.store.update("update fy_trip_booking set status='CANCELLED' where trip_id=1");
        AppActivityVo cancelled=summary();assertEquals(0,cancelled.getJoined());assertEquals(2,cancelled.getRemaining());
    }
    @Test void onlyPaidAndCompletedPeopleCountAcrossTrips() throws Exception {
        trip(1,"OPEN",rules("拉萨",29.65));trip(2,"FORMED",rules("拉萨",29.65));
        db.store.update("insert into fy_trip_booking values(1,'DRIVE',1,'UNPAID'),(1,'RIDE',1,'PAID'),(2,'RIDE',1,'COMPLETED'),(2,'DRIVE',1,'REFUNDED')");
        AppActivityVo before=summary();assertEquals(2,before.getJoined());assertEquals(1,before.getRemaining());
        db.store.update("update fy_trip_booking set status='PAID' where status='UNPAID'");
        AppActivityVo paid=summary();assertEquals(3,paid.getJoined());assertEquals(1,paid.getRemaining());
    }
    @Test void sharedQuotaStillAllowsDriveWhenRideHasOnePerson() throws Exception {
        Map<String,Object> rules=rules("拉萨",29.65);rules.put("quota_mode","SHARED");trip(1,"OPEN",rules);
        db.store.update("insert into fy_trip_booking values(1,'RIDE',1,'PAID')");assertEquals(new BigDecimal("100.00"),summary().getPrice());
    }
    @Test void fullTripsHaveNoNavigationOrAvailablePlaces() throws Exception {
        trip(1,"FORMED",rules("拉萨",29.65));db.store.update("insert into fy_trip_booking values(1,'DRIVE',2,'PAID')");
        AppActivityVo vo=summary();assertEquals(0,vo.getRemaining());assertEquals("已满员",vo.getRecruitStatus());assertNull(vo.getGatherLat());
    }
    @Test void futureFailedTripDoesNotClaimJourneyHasEnded() throws Exception {
        trip(1,"FAILED",rules("山咀港",21.85));
        db.store.update("update fy_trip set deadline=? where id=1",now().minusDays(1));
        AppActivityVo vo=summary();assertEquals("未成团",vo.getRecruitStatus());assertFalse(vo.getBookable());assertEquals(0,vo.getRemaining());
    }
    @Test void cutoffBeforeDepartureIsNotAnEndedJourney() throws Exception {
        trip(1,"FORMED",rules("清远",23.7));db.store.update("update fy_trip set deadline=?",now().minusHours(1));
        assertEquals("报名截止",summary().getRecruitStatus());assertFalse(summary().getBookable());
    }
    @Test void departedAndCompletedTripsHaveDifferentLabels() throws Exception {
        trip(1,"FORMED",rules("清远",23.7));db.store.update("update fy_trip set deadline=?,start_at=?,end_at=?",now().minusDays(4),now().minusDays(3),now().minusDays(1));
        assertEquals("行程中",summary().getRecruitStatus());
        db.store.update("update fy_trip set status='COMPLETED'");assertEquals("活动已结束",summary().getRecruitStatus());
    }
    @Test void laterOpenTripRestoresRecruitmentAfterAFailedTrip() throws Exception {
        trip(1,"FAILED",rules("清远",23.7));trip(2,"OPEN",rules("清远",23.7));
        AppActivityVo vo=summary();assertEquals("招募中",vo.getRecruitStatus());assertTrue(vo.getBookable());
    }
    @Test void latestCompletedTripIsNotLabelledByAnOlderFailure() throws Exception {
        trip(1,"FAILED",rules("清远",23.7));trip(2,"COMPLETED",rules("清远",23.7));
        db.store.update("update fy_trip set start_at=?,end_at=? where id=1",now().minusDays(10),now().minusDays(9));
        db.store.update("update fy_trip set start_at=?,end_at=? where id=2",now().minusDays(3),now().minusDays(2));
        assertEquals("活动已结束",summary().getRecruitStatus());
    }
    @Test void legacyActivityWithoutTripsKeepsExistingAddressAndPrice() throws Exception {
        AppActivityVo vo=summary();assertEquals("旧路线名称",vo.getGatherPlace());assertEquals(new BigDecimal("88.00"),vo.getPrice());
    }
    @Test void pastFailedTripStaysUnformed() throws Exception {
        trip(1,"FAILED",rules("清远",23.7));db.store.update("update fy_trip set start_at=?,end_at=?",now().minusDays(3),now().minusDays(1));
        assertEquals("未成团",summary().getRecruitStatus());assertFalse(summary().getBookable());
    }
    @Test void displayFollowsNextBookablePeriodAndUsesExplicitCrossYearDates() throws Exception {
        trip(1,"OPEN",rules("清远",23.7));trip(2,"OPEN",rules("清远",23.7));
        db.store.update("update fy_trip set start_at='2099-12-31 09:00:00',end_at='2100-01-02 18:00:00',deadline='2099-12-29 00:00:00' where id=2");
        assertNotEquals("2099年12月31日 — 2100年1月2日",summary().getDateText());
        db.store.update("update fy_trip set deadline=? where id=1",now().minusSeconds(1));
        assertEquals("2099年12月31日 — 2100年1月2日",summary().getDateText());assertTrue(summary().getBookable());
    }
}
