package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.feiying.domain.vo.AppActivityVo;

class ActivityReputationTest {
    RegressionDatabase db; ActivityReputation service;
    @BeforeEach void setup() {
        db=new RegressionDatabase();db.schema(
            "create table fy_favorite(member_id bigint,target_id bigint,target_type varchar(24))",
            "create table fy_trip(id bigint primary key,activity_id bigint,status varchar(24))",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,people int,status varchar(24))",
            "create table fy_trip_review(id bigint primary key,booking_id bigint unique,trip_id bigint,member_id bigint,experience_score int,service_score int,skill_score int,visible boolean,deleted boolean)",
            "create table fy_signup(signup_id bigint primary key,activity_id bigint,people_num int,signup_status varchar(24),del_flag varchar(1))",
            "create table fy_business_payment(id bigint primary key,kind varchar(24),business_id bigint,status varchar(24),paid_at timestamp)");
        service=new ActivityReputation(db.store);
        db.jdbc.update("insert into fy_trip values(1,101,'COMPLETED'),(2,101,'OPEN'),(3,102,'COMPLETED'),(4,103,'CANCELLED')");
    }
    AppActivityVo activity(long id) {AppActivityVo a=new AppActivityVo();a.setActivityId(id);a.setOrderNum(0);a.setIsFeatured("N");a.setRating(new BigDecimal("5"));a.setCommentCount(888);return a;}
    @Test void countsDistinctCurrentFavoritesForThisRouteOnlyAndUpdatesAfterRemoval() {
        db.jdbc.update("insert into fy_favorite values(1,101,'activity'),(2,101,'activity'),(2,101,'activity'),(3,101,'story'),(1,102,'activity'),(4,999,'activity')");
        AppActivityVo a=activity(101), b=activity(102), empty=activity(104);empty.setFavoriteCount(100L);
        service.enrich(Arrays.asList(a,b,empty));
        assertEquals(2L,a.getFavoriteCount());assertEquals(1L,b.getFavoriteCount());assertEquals(0L,empty.getFavoriteCount());
        db.jdbc.update("delete from fy_favorite where member_id=2 and target_id=101");
        service.enrich(Arrays.asList(a));assertEquals(1L,a.getFavoriteCount());
    }
    @Test void ignoresManualCountersAndResetsNoDataToNoRating() {
        AppActivityVo a=activity(104);a.setCompletedPeople(55L);service.enrich(Arrays.asList(a));
        assertNull(a.getRating());assertEquals(0,a.getCommentCount());assertEquals(0L,a.getCompletedPeople());assertEquals(0L,a.getRecentPaidPeople());
        assertDoesNotThrow(()->service.enrich(Collections.emptyList()));
    }
    @Test void countsParticipantsOnceIncludingRepeatTripsButExcludesUnfinishedCancelledAndRefunded() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,9,3,'COMPLETED'),(2,1,9,2,'COMPLETED'),(3,1,8,6,'REFUNDED'),(4,1,8,4,'CANCELLED'),(5,2,9,8,'PAID'),(6,2,9,7,'COMPLETED'),(7,3,9,1,'COMPLETED')");
        db.jdbc.update("insert into fy_trip_review values(1,1,1,9,5,4,3,true,false),(2,2,1,9,2,2,2,false,true),(3,3,1,8,5,5,5,true,false),(4,6,2,9,5,5,5,true,false)");
        db.jdbc.update("insert into fy_signup values(1,101,2,'已完成','0'),(2,101,3,'已退款','0'),(3,101,8,'已完成','2')");
        AppActivityVo a=activity(101),b=activity(102);service.enrich(Arrays.asList(a,b));
        assertEquals(7L,a.getCompletedPeople());assertEquals(2,a.getCommentCount());assertEquals(new BigDecimal("3.00"),a.getRating());
        assertEquals(1L,b.getCompletedPeople());assertNull(b.getRating());
        // Moderation cannot suppress a low score or create another pending review.
        db.jdbc.update("update fy_trip_review set visible=true,deleted=false where id=2");service.enrich(Arrays.asList(a));assertEquals(new BigDecimal("3.00"),a.getRating());
    }
    @Test void ratingRequiresBookingOwnerTripAndValidScoresAndUsesAllThreeDimensions() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,9,1,'COMPLETED'),(2,1,9,1,'COMPLETED'),(3,1,9,1,'COMPLETED'),(4,1,9,1,'COMPLETED')");
        db.jdbc.update("insert into fy_trip_review values(1,1,1,9,5,4,4,true,false),(2,2,1,8,5,5,5,true,false),(3,3,3,9,5,5,5,true,false),(4,4,1,9,6,5,5,true,false)");
        AppActivityVo a=activity(101);service.enrich(Arrays.asList(a));assertEquals(1,a.getCommentCount());assertEquals(new BigDecimal("4.33"),a.getRating());
        assertThrows(org.springframework.dao.DuplicateKeyException.class,()->db.jdbc.update("insert into fy_trip_review values(5,1,1,9,5,5,5,true,false)"));
    }
    @Test void popularityCountsOnlyRealPaidParticipantsInLastThirtyDays() {
        db.jdbc.update("insert into fy_trip_booking values(1,2,9,2,'PAID'),(2,1,9,3,'COMPLETED'),(3,2,8,8,'UNPAID'),(4,1,8,4,'REFUNDED'),(5,2,9,5,'PAID'),(6,4,9,7,'PAID')");
        for(int i=1;i<=6;i++)db.store.update("insert into fy_business_payment values(?,'BOOKING',?,'PAID',?)",i,i,i==5?now().minusDays(31):now().minusDays(1));
        db.jdbc.update("insert into fy_signup values(1,101,2,'进行中','0'),(2,101,3,'已退款','0')");
        db.store.update("insert into fy_business_payment values(7,'SIGNUP',1,'PAID',?),(8,'SIGNUP',2,'PAID',?)",now().minusDays(2),now().minusDays(2));
        AppActivityVo a=activity(101),b=activity(103);service.enrich(Arrays.asList(a,b));assertEquals(7L,a.getRecentPaidPeople());assertEquals(0L,b.getRecentPaidPeople());
        db.jdbc.update("update fy_trip_booking set status='REFUNDED' where id=1");service.enrich(Arrays.asList(a));assertEquals(5L,a.getRecentPaidPeople());
    }
    @Test void recommendationPrefersBookableThenPinsThenSmoothedQualityAndRecentHeat() {
        AppActivityVo closed=activity(1),pinned=activity(2),one=activity(3),many=activity(4),hot=activity(5);
        closed.setIsFeatured("Y");
        for(AppActivityVo a:Arrays.asList(pinned,one,many,hot))a.setBookable(true);
        pinned.setIsFeatured("Y");one.setCommentCount(1);many.setCommentCount(50);many.setRating(new BigDecimal("4.8"));hot.setCommentCount(0);hot.setRating(null);hot.setRecentPaidPeople(30L);
        List<AppActivityVo> rows=new ArrayList<>(Arrays.asList(closed,one,many,hot,pinned));ActivityReputation.sortRecommendations(rows);
        assertEquals(Arrays.asList(2L,5L,4L,3L,1L),rows.stream().map(AppActivityVo::getActivityId).collect(Collectors.toList()));
    }
    @Test void tiedScoresAndMultiplePinsHaveStableManualOrder() {
        AppActivityVo a=activity(1),b=activity(2),c=activity(3);a.setOrderNum(2);b.setOrderNum(1);c.setOrderNum(1);
        List<AppActivityVo> rows=new ArrayList<>(Arrays.asList(c,a,b));ActivityReputation.sortRecommendations(rows);assertEquals(Arrays.asList(b,c,a),rows);
        for(AppActivityVo v:rows)v.setIsFeatured("Y");a.setRecentPaidPeople(1000L);ActivityReputation.sortRecommendations(rows);assertEquals(Arrays.asList(b,c,a),rows);
    }
    @Test void historicalImportsDoNotCreateRatingsPopularityOrParticipants() {
        db.schema("create table fy_historical_review(id bigint primary key,activity_id bigint,content varchar(100),visible boolean,authorization_confirmed boolean)");
        db.jdbc.update("insert into fy_historical_review values(1,101,'历史客户反馈',true,true),(2,101,'另一条往期反馈',true,true)");
        AppActivityVo a=activity(101);service.enrich(Arrays.asList(a));
        assertNull(a.getRating());assertEquals(0,a.getCommentCount());assertEquals(0L,a.getCompletedPeople());assertEquals(0L,a.getRecentPaidPeople());
    }

    @Test void positiveFeaturedOrderBeatsTenDefaultZeroRoutesAndAppearsInFirstSix() {
        List<AppActivityVo> rows=new ArrayList<>();
        for(int i=1;i<=10;i++){AppActivityVo a=activity(i);a.setBookable(true);a.setIsFeatured("Y");rows.add(a);}
        AppActivityVo luotian=activity(179);luotian.setBookable(true);luotian.setIsFeatured("Y");luotian.setOrderNum(1);rows.add(luotian);
        ActivityReputation.sortRecommendations(rows);assertSame(luotian,rows.get(0));assertTrue(rows.subList(0,6).contains(luotian));
    }
    @Test void automaticFeaturedRoutesUseHeatAndCannotPushManualRoutesOrBookableGroupAside() {
        AppActivityVo manual=activity(1),automatic=activity(2),hot=activity(3),closed=activity(4),ordinary=activity(5);
        for(AppActivityVo a:Arrays.asList(manual,automatic,hot,ordinary))a.setBookable(true);
        for(AppActivityVo a:Arrays.asList(manual,automatic,hot,closed))a.setIsFeatured("Y");
        manual.setOrderNum(2);closed.setOrderNum(1);hot.setRecentPaidPeople(100L);ordinary.setOrderNum(1);ordinary.setRecentPaidPeople(1000L);
        List<AppActivityVo> rows=new ArrayList<>(Arrays.asList(closed,ordinary,automatic,manual,hot));ActivityReputation.sortRecommendations(rows);
        assertEquals(Arrays.asList(manual,hot,automatic,ordinary,closed),rows);
    }

    @Test void completedParticipationAndRatingSurviveAfterSalesRefundButPopularityDoesNot(){
        db.jdbc.update("insert into fy_trip_booking values(1,1,9,3,'COMPLETED'),(2,1,9,2,'REFUNDED')");
        db.jdbc.update("insert into fy_trip_completed_booking values(1,1,9)");
        db.jdbc.update("insert into fy_trip_review values(1,1,1,9,1,2,3,true,false),(2,2,1,9,5,5,5,true,false)");
        AppActivityVo a=activity(101);
        for(String status:Arrays.asList("COMPLETED","REFUNDING","REFUNDED")){
            db.jdbc.update("update fy_trip_booking set status=? where id=1",status);service.enrich(Arrays.asList(a));
            assertEquals(3L,a.getCompletedPeople());assertEquals(1,a.getCommentCount());assertEquals(new BigDecimal("2.00"),a.getRating());
        }
        assertEquals(0L,a.getRecentPaidPeople());
    }
}
