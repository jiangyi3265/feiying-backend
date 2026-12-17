package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;
import com.ruoyi.feiying.service.MemberIdentityService;

class RewardIsolationTest {
    RegressionDatabase db;
    OperationsService target,service;
    OperationsRewards rewards;
    @BeforeEach void setup(){
        db=new RegressionDatabase();
        db.schema(
            "create table fy_member(member_id bigint primary key,status varchar(1),del_flag varchar(1),withdrawable decimal(18,2),earnings decimal(18,2))",
            "create table fy_trip_booking(id bigint primary key,status varchar(24))",
            "create table fy_reward_task(id bigint primary key,event_key varchar(120) unique,member_id bigint,booking_id bigint,kind varchar(24),amount_cents bigint,status varchar(24),due_at timestamp,paid_at timestamp,reason varchar(500))",
            "create table fy_wallet_ledger(event_key varchar(120) primary key,member_id bigint,delta_cents bigint,kind varchar(24),business_id bigint)",
            "create table fy_member_notice(event_key varchar(120) primary key,member_id bigint,kind varchar(24),title varchar(100),body varchar(500),page varchar(100))",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        target=spy(new OperationsService(db.store,mock(MemberIdentityService.class)));
        service=db.transactional(target);
        rewards=new OperationsRewards(db.store,service,db.manager);
    }
    void task(long id,String memberStatus,String bookingStatus){
        db.store.update("insert into fy_member values(?,?, '0',0,0)",id,memberStatus);
        db.store.update("insert into fy_trip_booking values(?,?)",id,bookingStatus);
        db.store.update("insert into fy_reward_task(id,event_key,member_id,booking_id,kind,amount_cents,status,due_at) values(?,?,?,?, 'REFERRAL',1234,'PENDING',?)",id,"reward:"+id,id,id,now().minusDays(1));
    }
    String status(long id){return text(db.store.required("select status from fy_reward_task where id=?",id),"status");}
    void balance(long id,String expected){assertEquals(0,new BigDecimal(expected).compareTo((BigDecimal)db.store.required("select withdrawable from fy_member where member_id=?",id).get("withdrawable")));}

    @Test void disabledRecipientGoesToReviewWhileNextRewardCommits(){
        task(1,"1","COMPLETED");task(2,"0","COMPLETED");rewards.processDue();
        assertEquals("REVIEW",status(1));assertEquals("SUCCESS",status(2));balance(1,"0");balance(2,"12.34");
        assertTrue(text(db.store.required("select reason from fy_reward_task where id=1"),"reason").contains("停用"));
    }
    @Test void deletedRecipientDoesNotBlockOthers(){
        task(1,"0","COMPLETED");task(2,"0","COMPLETED");db.store.update("update fy_member set del_flag='2' where member_id=1");
        rewards.processDue();assertEquals("REVIEW",status(1));assertEquals("SUCCESS",status(2));
    }
    @Test void exceptionAfterCreditRollsBackLedgerBalanceAndTaskThenContinues(){
        task(1,"0","COMPLETED");task(2,"0","COMPLETED");
        doThrow(new IllegalStateException("simulated notification failure")).when(target).notice(eq(1L),anyString(),anyString(),anyString(),anyString(),anyString());
        rewards.processDue();assertEquals("REVIEW",status(1));assertEquals("SUCCESS",status(2));balance(1,"0");balance(2,"12.34");
        assertEquals(0,db.store.count("select count(*) from fy_wallet_ledger where member_id=1"));
        assertEquals(0,db.store.count("select count(*) from fy_member_notice where member_id=1"));
        assertNull(db.store.required("select paid_at from fy_reward_task where id=1").get("paid_at"));
    }
    @Test void reactivationAndAdminApprovalRetryOnlyOnce(){
        task(1,"1","COMPLETED");rewards.processDue();db.store.update("update fy_member set status='0' where member_id=1");
        new TransactionTemplate(db.manager).executeWithoutResult(tx->new OperationsExpansion(db.store,service).rewardReview(1,true,"已核对账户","test"));
        rewards.processDue();rewards.processDue();assertEquals("SUCCESS",status(1));balance(1,"12.34");
        assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger"));
    }
    @Test void unfinishedAndNotYetDueTasksNeverCredit(){
        task(1,"0","REFUNDED");task(2,"0","COMPLETED");db.store.update("update fy_reward_task set due_at=? where id=2",now().plusDays(1));
        rewards.processDue();assertEquals("CANCELLED",status(1));assertEquals("PENDING",status(2));balance(1,"0");balance(2,"0");
    }
    @Test void simultaneousWorkersCannotDuplicateCredit() throws Exception {
        task(1,"0","COMPLETED");ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
        try{
            Callable<Void> work=()->{start.await();rewards.processDue();return null;};
            Future<Void> a=pool.submit(work),b=pool.submit(work);start.countDown();a.get(10,TimeUnit.SECONDS);b.get(10,TimeUnit.SECONDS);
            assertEquals("SUCCESS",status(1));balance(1,"12.34");assertEquals(1,db.store.count("select count(*) from fy_wallet_ledger"));
        }finally{pool.shutdownNow();}
    }
    @Test void callerRollbackCannotUndoAnIndependentlyCommittedReward(){
        task(1,"0","COMPLETED");new TransactionTemplate(db.manager).executeWithoutResult(tx->{rewards.processDue();tx.setRollbackOnly();});
        assertEquals("SUCCESS",status(1));balance(1,"12.34");
    }
}
