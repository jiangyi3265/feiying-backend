package com.ruoyi.feiying.operations;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReviewInsightsTest {
    RegressionDatabase db; ReviewInsights service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_activity(activity_id bigint primary key,title varchar(200),status varchar(1),del_flag varchar(1))",
            "create table fy_trip(id bigint primary key,activity_id bigint,status varchar(24),start_at timestamp)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,people int,status varchar(24))",
            "create table fy_trip_review(id bigint primary key,booking_id bigint unique,trip_id bigint,member_id bigint,leader_id bigint,experience_score int,service_score int,skill_score int,content varchar(1000),visible boolean,deleted boolean,create_time timestamp)",
            "create table fy_leader(member_id bigint primary key,name varchar(100))",
            "create table fy_historical_review(id bigint primary key,activity_id bigint,content varchar(100))");
        db.jdbc.update("insert into fy_activity values(101,'青甘新大环线','0','0'),(102,'五台山','0','0'),(103,'已下架','1','0')");
        db.jdbc.update("insert into fy_trip values(1,101,'COMPLETED','2026-09-01'),(2,101,'OPEN','2026-11-01'),(3,102,'COMPLETED','2026-08-01'),(4,103,'COMPLETED','2026-08-01')");
        db.jdbc.update("insert into fy_leader values(10,'王领队'),(11,'李领队')");
        service=db.transactional(new ReviewInsights(db.store));
    }
    void review(int id,int trip,int leader,int e,int s,int k,boolean visible,boolean deleted){
        db.jdbc.update("insert into fy_trip_booking values(?,?,99,3,'COMPLETED')",id,trip);
        db.jdbc.update("insert into fy_trip_review values(?,?,?,99,?,?,?,?,?, ?,?,'2026-10-01')",id,id,trip,leader,e,s,k,"客户原文"+id,visible,deleted);
    }
    @SuppressWarnings("unchecked") Map<String,Object> summary(Map<String,Object> r){return (Map<String,Object>)r.get("summary");}
    @SuppressWarnings("unchecked") List<Map<String,Object>> list(Map<String,Object> r,String key){return (List<Map<String,Object>>)r.get(key);}
    long number(Map<String,Object> r,String key){return ((Number)r.get(key)).longValue();}
    @Test void noRatingsRemainsEmptyAndImportsDoNotBecomeRatings(){
        db.jdbc.update("insert into fy_historical_review values(1,101,'授权往期评价')");
        Map<String,Object> r=service.published(101,0);assertNull(summary(r).get("rating"));assertEquals(0,number(summary(r),"review_count"));assertTrue(list(r,"items").isEmpty());
        assertEquals(5,list(summary(r),"distribution").size());
        assertThrows(RuntimeException.class,()->service.published(-1,0));assertThrows(RuntimeException.class,()->service.admin(-1,0));
    }
    @Test void distributionAndThreeDimensionsUseFullEligibleSetEvenWhenTextHidden(){
        review(1,1,10,5,5,5,true,false);review(2,1,10,5,4,4,false,true);review(3,1,10,1,2,2,true,false);
        Map<String,Object> r=service.published(101,0),s=summary(r);
        assertEquals(new BigDecimal("3.67"),s.get("rating"));assertEquals(new BigDecimal("3.67"),s.get("experience_score"));assertEquals(3,number(s,"review_count"));assertEquals(2,number(r,"visible_count"));
        List<Map<String,Object>> bars=list(s,"distribution");assertEquals(1,number(bars.get(0),"count"));assertEquals(1,number(bars.get(1),"count"));assertEquals(1,number(bars.get(3),"count"));assertEquals(0,number(bars.get(2),"count"));
    }
    @Test void rejectsRefundsWrongOwnerWrongTripUnfinishedAndInvalidScores(){
        review(1,1,10,5,5,5,true,false);review(2,1,10,5,5,5,true,false);review(3,1,10,5,5,5,true,false);review(4,2,10,5,5,5,true,false);review(5,1,10,6,5,5,true,false);review(6,1,10,5,5,5,true,false);
        db.jdbc.update("update fy_trip_booking set status='REFUNDED' where id=2");db.jdbc.update("update fy_trip_review set member_id=98 where id=3");db.jdbc.update("update fy_trip_review set trip_id=3 where id=6");
        assertEquals(1,number(summary(service.published(101,0)),"review_count"));assertEquals(1,list(service.published(101,0),"items").size());
    }
    @Test void publicRowsAreAnonymousAndContainNoCustomerOrBookingIdentifiers(){
        review(1,1,10,5,4,3,true,false);Map<String,Object> row=list(service.published(101,0),"items").get(0);
        assertEquals(new HashSet<>(Arrays.asList("id","experience_score","service_score","skill_score","content","create_time","travel_date","leader_name","display_name")),row.keySet());
        assertEquals("匿名车友",row.get("display_name"));assertEquals("2026-09-01",row.get("travel_date"));assertEquals("王领队",row.get("leader_name"));
    }
    @Test void cursorPaginationNeverChangesWholeRouteSummary(){
        for(int n=1;n<=25;n++)review(n,1,10,5,5,5,true,false);
        Map<String,Object> first=service.published(101,0);assertEquals(20,list(first,"items").size());assertEquals(true,first.get("has_more"));assertEquals(25,number(summary(first),"review_count"));
        Map<String,Object> next=service.published(101,number(first,"next_before_id"));assertEquals(5,list(next,"items").size());assertEquals(false,next.get("has_more"));assertEquals(25,number(summary(next),"review_count"));
        Set<Object> ids=new HashSet<>();list(first,"items").forEach(r->ids.add(r.get("id")));list(next,"items").forEach(r->assertTrue(ids.add(r.get("id"))));
    }
    @Test void inactiveRouteIsNotExposedPubliclyButRemainsInAdminReview(){
        review(1,4,10,2,2,2,true,false);assertEquals(0,number(summary(service.published(103,0)),"review_count"));assertEquals(1,number(summary(service.admin(103,0)),"review_count"));
        db.jdbc.update("update fy_activity set status='0',del_flag='2' where activity_id=103");assertTrue(list(service.published(103,0),"items").isEmpty());
    }
    @Test void adminFiltersTripAndLeaderAndKeepsLowHiddenFeedbackForFollowup(){
        review(1,1,10,5,2,5,false,true);review(2,1,11,5,5,5,true,false);review(3,3,10,4,4,4,true,false);
        Map<String,Object> all=service.admin(0,0);assertEquals(3,number(summary(all),"review_count"));assertEquals(3,list(all,"trips").size());assertEquals(1,list(all,"follow_up").size());
        Map<String,Object> selected=service.admin(101,10);assertEquals(1,number(summary(selected),"review_count"));assertEquals(new BigDecimal("2.00"),summary(selected).get("service_score"));assertEquals(true,list(selected,"follow_up").get(0).get("deleted"));
        assertEquals(1,list(selected,"trips").size());assertEquals(0,number(summary(service.admin(102,11)),"review_count"));
    }

    @Test void completedCustomersKeepLowScoresThroughRefundWhilePretripRefundsStayExcluded(){
        review(1,1,10,1,2,3,true,false);review(2,1,10,5,5,5,true,false);
        db.jdbc.update("insert into fy_trip_completed_booking values(1,1,99)");
        db.jdbc.update("update fy_trip_booking set status='REFUNDED' where id=2");
        for(String status:Arrays.asList("COMPLETED","REFUNDING","REFUNDED")){
            db.jdbc.update("update fy_trip_booking set status=? where id=1",status);
            Map<String,Object> pub=service.published(101,0),admin=service.admin(101,10);
            assertEquals(1,number(summary(pub),"review_count"));assertEquals(new BigDecimal("2.00"),summary(pub).get("rating"));
            assertEquals(summary(pub),summary(admin));assertEquals(1,list(pub,"items").size());assertEquals(1,list(admin,"follow_up").size());
        }
        db.jdbc.update("update fy_trip_review set visible=false,deleted=true where id=1");
        assertEquals(1,number(summary(service.published(101,0)),"review_count"));assertTrue(list(service.published(101,0),"items").isEmpty());
        db.jdbc.update("update fy_trip_completed_booking set member_id=123 where booking_id=1");
        assertEquals(0,number(summary(service.published(101,0)),"review_count"));
    }
}
