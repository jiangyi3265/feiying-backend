package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;

/** Persistent queues are authoritative. Errors remain visible for staff and are retried by original order number. */
@Component
public class OperationsWorker {
    @org.springframework.beans.factory.annotation.Autowired private ShopOperations commerce;private final OperationsExpansion extra;private final OperationsStore db;private final OperationsService service;private final OperationsPayments pay;private final Environment env;
    public OperationsWorker(OperationsStore db,OperationsService service,OperationsPayments pay,Environment env,OperationsExpansion extra){this.extra=extra;this.db=db;this.service=service;this.pay=pay;this.env=env;}
    private long paymentCursor=0,payoutCursor=0;
    @Scheduled(fixedDelay=60000,initialDelay=30000)
    public void tick(){if(!env.getProperty("FEIYING_OPERATIONS_ENABLED",Boolean.class,false))return;
        attempt(()->extra.rewardsDue());attempt(()->commerce.promotionNotices());
        for(Map<String,Object> row:db.list("select id from fy_trip where status='OPEN' and deadline<=now() limit 50"))attempt(()->service.failTrip(number(row,"id")));
        List<Map<String,Object>> pending=db.list("select id from fy_business_payment where (status in ('CREATING','READY') or (status='UNPAID' and expires_at<=now())) and id>? order by id limit 100",paymentCursor);
        paymentCursor=pending.size()==100?number(pending.get(pending.size()-1),"id"):0;
        for(Map<String,Object> row:pending)attempt(()->{Map<String,Object> p=db.required("select * from fy_business_payment where id=?",row.get("id"));pay.query(number(p,"id"),!date(p.get("expires_at")).isAfter(now()));});
        for(Map<String,Object> row:db.list("select id from fy_business_refund where status in ('PENDING','PROCESSING') order by update_time limit 50"))try{pay.refund(number(row,"id"));}catch(Exception e){db.update("update fy_business_refund set error_message='渠道处理未确认，请核对渠道配置和原退款单',update_time=now() where id=?",row.get("id"));}
        List<Map<String,Object>> transfers=db.list("select id from fy_business_payout where status in ('APPROVED','PROCESSING','WAIT_USER_CONFIRM') and id>? order by id limit 50",payoutCursor);
        payoutCursor=transfers.size()==50?number(transfers.get(transfers.size()-1),"id"):0;
        for(Map<String,Object> row:transfers)try{pay.transfer(number(row,"id"));}catch(Exception e){db.update("update fy_business_payout set error_message='渠道处理未确认，请核对转账场景和原转账单' where id=?",row.get("id"));}
    }
    private void attempt(Runnable action){try{action.run();}catch(Exception e){/* Retry next tick, without logging personal data or credentials. */}}
}
