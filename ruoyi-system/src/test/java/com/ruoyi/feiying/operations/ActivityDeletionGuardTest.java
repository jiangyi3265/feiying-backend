package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.*;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyActivity;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.service.MemberIdentityService;
import com.ruoyi.feiying.service.impl.FyActivityServiceImpl;

class ActivityDeletionGuardTest {
    RegressionDatabase db;FyActivityServiceImpl activities;OperationsService operations;
    @BeforeEach void setup() throws Exception {
        db=new RegressionDatabase();db.schema(
            "create table fy_activity(activity_id bigint primary key,del_flag varchar(1))",
            "create table fy_signup(activity_id bigint,del_flag varchar(1))",
            "create table fy_trip(id bigint auto_increment primary key,activity_id bigint,leader_id bigint,start_at timestamp,end_at timestamp,deadline timestamp,min_people int,capacity int,drive_cents bigint,ride_cents bigint,manual_allowed boolean,settlement_bps int,advance_limit_cents bigint,review_reward_cents bigint,referral_coupon_cents bigint,referral_cash_cents bigint,coupon_days int,contract_text varchar(100),support_json varchar(100),contract_file varchar(100),rules_json varchar(4000))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_activity values(7,'0')");
        FyActivityMapper mapper=mock(FyActivityMapper.class);
        when(mapper.selectFyActivityForUpdate(anyLong())).thenAnswer(call->{long id=call.getArgument(0);Map<String,Object> row=db.store.one("select activity_id from fy_activity where activity_id=? and del_flag='0' for update",id);if(row==null)return null;FyActivity a=new FyActivity();a.setActivityId(id);return a;});
        when(mapper.countSignups(anyLong())).thenAnswer(call->(int)db.store.count("select count(*) from fy_signup where activity_id=? and del_flag='0'",call.<Long>getArgument(0)));
        String relatedSql=FyActivityMapper.class.getMethod("selectRelatedTripForUpdate",Long.class).getAnnotation(Select.class).value()[0].replace("#{activityId}","?");
        when(mapper.selectRelatedTripForUpdate(anyLong())).thenAnswer(call->{Map<String,Object> row=db.store.one(relatedSql,call.<Long>getArgument(0));return row==null?null:number(row,"id");});
        when(mapper.deleteFyActivityByActivityId(anyLong())).thenAnswer(call->db.store.update("update fy_activity set del_flag='2' where activity_id=?",call.<Long>getArgument(0)));
        FyActivityServiceImpl target=new FyActivityServiceImpl();Field field=target.getClass().getDeclaredField("fyActivityMapper");field.setAccessible(true);field.set(target,mapper);activities=db.transactional(target);
        OperationsService op=spy(new OperationsService(db.store,mock(MemberIdentityService.class)));doReturn(map()).when(op).requireLeader(anyLong());operations=db.transactional(op);
    }
    Map<String,Object> trip(){return map("activity_id",7,"leader_id",10,"start_at",now().plusDays(3),"end_at",now().plusDays(4),"deadline",now().plusDays(2),"min_people",1,"capacity",2,"drive_cents",10000,"ride_cents",30000,"settlement_bps",0,"advance_limit_cents",0,"review_reward_cents",0,"referral_coupon_cents",0,"referral_cash_cents",0,"coupon_days",30);}
    @Test void anyRelatedTripPreventsDeletionEvenWithoutLegacyBookings(){
        operations.saveTrip(trip(),"test");assertThrows(ServiceException.class,()->activities.deleteFyActivityByActivityId(7L));assertEquals("0",text(db.store.required("select del_flag from fy_activity where activity_id=7"),"del_flag"));
    }
    @Test void legacyBookingsStillPreventDeletion(){
        db.store.update("insert into fy_signup values(7,'0')");assertThrows(ServiceException.class,()->activities.deleteFyActivityByActivityId(7L));
    }
    @Test void unusedActivityCanBeDeletedButCannotReceiveANewTrip(){
        assertEquals(1,activities.deleteFyActivityByActivityId(7L));assertThrows(ServiceException.class,()->operations.saveTrip(trip(),"test"));assertEquals(0,db.store.count("select count(*) from fy_trip"));
    }
    @Test void batchDeletionRollsBackEarlierRowsIfLaterActivityHasATrip(){
        db.store.update("insert into fy_activity values(6,'0')");operations.saveTrip(trip(),"test");
        assertThrows(ServiceException.class,()->activities.deleteFyActivityByActivityIds(new Long[]{6L,7L}));
        assertEquals("0",text(db.store.required("select del_flag from fy_activity where activity_id=6"),"del_flag"));
    }
    @Test void concurrentTripCreationWaitsForDeletionAndRejectsAfterItCommits() throws Exception {
        ExecutorService pool=Executors.newSingleThreadExecutor();CountDownLatch started=new CountDownLatch(1);
        try{
            Future<?>[] creation=new Future<?>[1];
            new TransactionTemplate(db.manager).executeWithoutResult(tx->{
                activities.deleteFyActivityByActivityId(7L);
                creation[0]=pool.submit(()->{started.countDown();return operations.saveTrip(trip(),"test");});
                try{assertTrue(started.await(2,TimeUnit.SECONDS));assertThrows(TimeoutException.class,()->creation[0].get(150,TimeUnit.MILLISECONDS));}catch(InterruptedException e){throw new RuntimeException(e);}
            });
            ExecutionException rejected=assertThrows(ExecutionException.class,()->creation[0].get(5,TimeUnit.SECONDS));assertTrue(rejected.getCause() instanceof ServiceException);
            assertEquals(0,db.store.count("select count(*) from fy_trip"));
        }finally{pool.shutdownNow();}
    }
    @Test void concurrentDeletionWaitsForTripCreationThenPreservesActivity() throws Exception {
        ExecutorService pool=Executors.newSingleThreadExecutor();CountDownLatch started=new CountDownLatch(1);
        try{
            Future<?>[] deletion=new Future<?>[1];
            new TransactionTemplate(db.manager).executeWithoutResult(tx->{
                operations.saveTrip(trip(),"test");
                deletion[0]=pool.submit(()->{started.countDown();return activities.deleteFyActivityByActivityId(7L);});
                try{assertTrue(started.await(2,TimeUnit.SECONDS));assertThrows(TimeoutException.class,()->deletion[0].get(150,TimeUnit.MILLISECONDS));}catch(InterruptedException e){throw new RuntimeException(e);}
            });
            ExecutionException rejected=assertThrows(ExecutionException.class,()->deletion[0].get(5,TimeUnit.SECONDS));assertTrue(rejected.getCause() instanceof ServiceException);
            assertEquals("0",text(db.store.required("select del_flag from fy_activity where activity_id=7"),"del_flag"));
        }finally{pool.shutdownNow();}
    }
}
