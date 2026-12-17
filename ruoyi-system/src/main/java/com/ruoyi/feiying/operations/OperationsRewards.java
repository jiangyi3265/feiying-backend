package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** A reward, its ledger entry, balance and notification commit or roll back together. */
@Service
public class OperationsRewards {
    private static final Logger log=LoggerFactory.getLogger(OperationsRewards.class);
    private final OperationsStore db;
    private final OperationsService service;
    private final TransactionTemplate transaction;

    public OperationsRewards(OperationsStore db,OperationsService service,PlatformTransactionManager manager){
        this.db=db;this.service=service;
        transaction=new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void processDue(){
        // Do not lock a batch: concurrent workers recheck each task under its own row lock.
        for(Map<String,Object> row:db.list("select id from fy_reward_task where status='PENDING' and due_at<=now() order by id limit 100")){
            long id=number(row,"id");
            try{
                transaction.executeWithoutResult(status->process(id));
            }catch(RuntimeException failure){
                // The failed transaction has ended; persist the review state in a fresh one.
                log.warn("Reward {} rolled back; moving to manual review",id);
                try{
                    transaction.executeWithoutResult(status->db.update("update fy_reward_task set status='REVIEW',reason=? where id=? and status='PENDING'",
                        "入账处理失败，已回滚；请核对账户和账务后审核重试",id));
                }catch(RuntimeException unavailable){
                    log.error("Could not persist review state for reward {}; it remains pending for retry",id);
                }
            }
        }
    }

    private void process(long id){
        Map<String,Object> row=db.one("select * from fy_reward_task where id=? and status='PENDING' and due_at<=now() for update",id);
        if(row==null)return;
        Map<String,Object> booking=db.one("select status from fy_trip_booking where id=? for update",row.get("booking_id"));
        if(booking==null||!"COMPLETED".equals(text(booking,"status"))){
            db.update("update fy_reward_task set status='CANCELLED',reason='订单未完成或已退款' where id=?",id);
            return;
        }
        Map<String,Object> member=db.one("select status,del_flag from fy_member where member_id=? for update",row.get("member_id"));
        if(member==null||!"0".equals(text(member,"status"))||!"0".equals(text(member,"del_flag"))){
            db.update("update fy_reward_task set status='REVIEW',reason=? where id=?","收款会员已停用或删除，请核对账户状态后审核重试",id);
            return;
        }
        service.credit(number(row,"member_id"),text(row,"event_key"),number(row,"amount_cents"),text(row,"kind"),number(row,"booking_id"));
        db.update("update fy_reward_task set status='SUCCESS',reason=null,paid_at=now() where id=?",id);
        service.notice(number(row,"member_id"),"reward:"+id,"REWARD","收益已入账","可在收益与提现中查看明细","pages/member/wallet");
    }
}
