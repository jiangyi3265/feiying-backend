package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class TripForecastTest {
    RegressionDatabase db;
    OperationsService operations;
    TripForecastService forecasts;

    @BeforeEach void setup() {
        db = new RegressionDatabase();
        db.schema(
            "create table fy_activity(activity_id bigint primary key,del_flag varchar(1),status varchar(1),recruit_closed_manually boolean,schedule_text varchar(8000))",
            "create table fy_trip(id bigint auto_increment primary key,activity_id bigint,leader_id bigint,start_at timestamp,end_at timestamp,deadline timestamp,min_people int,capacity int,drive_cents bigint,ride_cents bigint,manual_allowed boolean,settlement_bps int,advance_limit_cents bigint,review_reward_cents bigint,referral_coupon_cents bigint,referral_cash_cents bigint,coupon_days int,contract_text varchar(20000),support_json varchar(4000),contract_file varchar(100),rules_json varchar(4000),status varchar(20) default 'OPEN',version int default 0)",
            "create table fy_private_file(id varchar(80),member_id bigint,media_type varchar(80))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_activity values(7,'0','0',false,'')");
        OperationsService target = spy(new OperationsService(db.store, mock(MemberIdentityService.class)));
        doReturn(map()).when(target).requireLeader(anyLong());
        operations = db.transactional(target);
        forecasts = db.transactional(new TripForecastService(db.store, operations));
    }

    Map<String,Object> template() {
        LocalDate date = now().toLocalDate().plusDays(10);
        Map<String,Object> body = map("activity_id",7,"leader_id",10,"min_people",15,"capacity",30,
            "drive_cents",113000,"ride_cents",169900,"manual_allowed",true,"settlement_bps",1000,
            "advance_limit_cents",20000,"review_reward_cents",100,"referral_coupon_cents",200,
            "referral_cash_cents",300,"coupon_days",30,"quota_mode","SHARED",
            "gather_name","山咀港码头","gather_address","集合地址","gather_lat",21.7,"gather_lng",112.7,
            "cancel_enabled",true,"refund_enabled",true,"refund_sla_hours",24,"refund_fee_mode","CALENDAR_DAYS_V1",
            "contract_text","团期协议","contract_file","contract-pdf",
            "support",Collections.singletonList(map("type","摄影","title","跟车航拍","description","随队拍摄")),
            "start_at",date.atTime(8,30),"end_at",date.plusDays(1).atTime(18,0),"deadline",date.minusDays(2).atTime(0,0));
        db.store.update("insert into fy_private_file values('contract-pdf',0,'application/pdf')");
        return operations.saveTrip(body,"test");
    }

    String plan(int offset) {
        LocalDate start = now().toLocalDate().plusDays(offset);
        return start + "—" + start.plusDays(1);
    }

    void setPlan(String plan) {
        db.store.update("update fy_activity set schedule_text=? where activity_id=7",plan);
    }

    @Test void acceptsPublishedDateFormatsAndYearRollover() {
        List<LocalDate[]> ranges = TripForecasts.dates("2026年11月14日–15日\n2026年11月21日–11月22日\n2026-12-31—2027-01-02\n2026/12/31~1/2\n节假日另行通知");
        assertEquals(4,ranges.size());
        assertEquals(LocalDate.of(2026,11,15),ranges.get(0)[1]);
        assertEquals(LocalDate.of(2027,1,2),ranges.get(3)[1]);
    }

    @Test void invalidDateOrReverseRangeIsRejected() {
        assertThrows(ServiceException.class,()->TripForecasts.dates("2027年2月29日–3月1日"));
        assertThrows(ServiceException.class,()->TripForecasts.dates("2026年11月14日–13日"));
        assertThrows(ServiceException.class,()->TripForecasts.dates(String.join("\n",Collections.nCopies(105,"2026年11月14日–15日"))));
        assertTrue(TripForecasts.dates("11月14日–15日\n待定\n").isEmpty());
    }

    @Test void newForecastCopiesTheLatestRateAsItsOwnInitialTerms() {
        Map<String,Object> first=template();
        new OperationsAdmin(db.store,operations).updateReferralRate(number(first,"id"),map("version",0,"referral_bps",375),"staff");
        setPlan(plan(17));
        assertEquals(1,forecasts.synchronize(7,null,"test"));
        Map<String,Object> rules=TripRules.read(db.store.required("select * from fy_trip order by id desc limit 1"));
        assertEquals(375,number(rules,"referral_bps"));
        assertEquals(0,number(rules,"referral_fixed_cents"));
        assertFalse(rules.containsKey(TripRules.NEW_BOOKING_REFERRAL_BPS));
    }
    @Test void copiesCommercialSettingsWhileShiftingDatesAndDeadline() {
        Map<String,Object> original = template();
        setPlan(plan(17)+"\n"+plan(24));
        assertEquals(2,forecasts.synchronize(7,null,"test"));
        List<Map<String,Object>> rows = db.store.list("select * from fy_trip order by id");
        assertEquals(original,rows.get(0));
        for (Map<String,Object> generated : rows.subList(1,rows.size())) {
            for (String field : Arrays.asList("leader_id","min_people","capacity","drive_cents","ride_cents","manual_allowed",
                "settlement_bps","advance_limit_cents","review_reward_cents","referral_coupon_cents","referral_cash_cents",
                "coupon_days","contract_text","contract_file","support_json","rules_json")) {
                assertEquals(original.get(field),generated.get(field),field);
            }
            assertEquals("OPEN",generated.get("status"));
            LocalDateTime start = date(generated.get("start_at"));
            assertEquals(LocalTime.of(8,30),start.toLocalTime());
            assertEquals(start.toLocalDate().plusDays(1).atTime(18,0),date(generated.get("end_at")));
            assertEquals(start.toLocalDate().minusDays(2).atStartOfDay(),date(generated.get("deadline")));
        }
        assertEquals(0,forecasts.synchronize(7,null,"test"));
        assertEquals(rows,db.store.list("select * from fy_trip order by id"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"FAILED", "CANCELLED"})
    void existingClosedDatesAreNotReopenedAndExpiredPlansAreSkipped(String status) {
        Map<String,Object> original = template();
        db.store.update("update fy_trip set status=? where id=?",status,original.get("id"));
        setPlan(plan(10)+"\n"+plan(1)+"\n"+plan(-7)+"\n"+plan(17)+"\n"+plan(17));
        assertEquals(1,forecasts.synchronize(7,null,"test"));
        assertEquals(status,db.store.one("select status from fy_trip where id=?",original.get("id")).get("status"));
        assertEquals(2,db.store.count("select count(*) from fy_trip"));
    }

    @Test void unpublishedDeletedAndManuallyClosedRoutesDoNotGenerate() {
        template();setPlan(plan(17));
        db.store.update("update fy_activity set status='1' where activity_id=7");
        assertEquals(0,forecasts.synchronize(7,null,"test"));
        db.store.update("update fy_activity set status='0',del_flag='2' where activity_id=7");
        assertEquals(0,forecasts.synchronize(7,null,"test"));
        db.store.update("update fy_activity set del_flag='0',recruit_closed_manually=true where activity_id=7");
        assertEquals(0,forecasts.synchronize(7,null,"test"));
        assertEquals(1,db.store.count("select count(*) from fy_trip"));
    }

    @Test void missingTemplateProvidesActionableError() {
        setPlan(plan(17));
        assertTrue(assertThrows(ServiceException.class,()->forecasts.synchronize(7,null,"test")).getMessage().contains("请先配置一期团期"));
    }

    @Test void preferredTemplateWinsOverLatestTrip() {
        Map<String,Object> original = template();
        Map<String,Object> second = new LinkedHashMap<>(original);
        second.remove("id");second.put("drive_cents",99900);
        second.putAll(TripForecasts.period(TripForecasts.dates(plan(20)).get(0),original));
        second.putAll(TripRules.read(original));
        operations.saveTrip(second,"test");
        setPlan(plan(27));
        forecasts.synchronize(7,number(original,"id"),"test");
        assertEquals(113000,number(db.store.one("select drive_cents from fy_trip order by id desc limit 1"),"drive_cents"));
    }

    @Test void invalidLaterPeriodRollsBackAllGeneratedRows() {
        template();
        db.store.update("update fy_trip set end_at=dateadd('DAY',1,cast(start_at as date))");
        LocalDate sameDay = now().toLocalDate().plusDays(24);
        setPlan(plan(17)+"\n"+sameDay+"—"+sameDay);
        long audits = db.store.count("select count(*) from fy_operations_audit");
        assertThrows(ServiceException.class,()->forecasts.synchronize(7,null,"test"));
        assertEquals(1,db.store.count("select count(*) from fy_trip"));
        assertEquals(audits,db.store.count("select count(*) from fy_operations_audit"));
    }

    @Test void concurrentSynchronizationGeneratesEachDateOnce() throws Exception {
        template();setPlan(plan(17)+"\n"+plan(24));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Integer> task = ()->{start.await();return forecasts.synchronize(7,null,"test");};
            Future<Integer> first = pool.submit(task);
            Future<Integer> second = pool.submit(task);
            start.countDown();
            assertEquals(2,first.get(10,TimeUnit.SECONDS)+second.get(10,TimeUnit.SECONDS));
            assertEquals(3,db.store.count("select count(*) from fy_trip"));
        } finally { pool.shutdownNow(); }
    }

    @Test void workerHonorsFeatureGateAndContinuesAfterOneInvalidRoute() {
        template();setPlan(plan(17));
        db.store.update("insert into fy_activity values(8,'0','0',false,?)",plan(24));
        db.store.update("insert into fy_activity values(9,'0','0',false,?)",plan(24));
        TripForecastService mockForecasts = mock(TripForecastService.class);
        doThrow(new ServiceException("invalid template")).when(mockForecasts).synchronize(8,null,"trip-forecast-worker");
        MockEnvironment env = new MockEnvironment();
        TripForecastWorker worker = new TripForecastWorker(db.store,mockForecasts,env);
        worker.tick();verifyNoInteractions(mockForecasts);
        env.setProperty("FEIYING_OPERATIONS_ENABLED","true");
        worker.tick();
        verify(mockForecasts).synchronize(7,null,"trip-forecast-worker");
        verify(mockForecasts).synchronize(8,null,"trip-forecast-worker");
        verify(mockForecasts).synchronize(9,null,"trip-forecast-worker");
    }
}
