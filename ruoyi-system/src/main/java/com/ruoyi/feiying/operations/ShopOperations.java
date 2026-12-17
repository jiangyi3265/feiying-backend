package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.feiying.mapper.ShopMapper;

/** Merchandise uses the same verified payment/refund queue as trip bookings. */
@Service @Transactional
public class ShopOperations {
    private final OperationsStore db; private final ShopMapper shop;
    public ShopOperations(OperationsStore db,ShopMapper shop){this.db=db;this.shop=shop;}
    public List<Map<String,Object>> items(Map<String,Object> order) {
        List<Map<String,Object>> lines=shop.items(number(order,"orderId"));
        if(lines!=null&&!lines.isEmpty())return lines;
        return Collections.singletonList(map("productId",order.get("productId"),"title",order.get("title"),"image",order.get("image"),"quantity",order.get("quantity"),"unitCents",order.get("unitCents"),"totalCents",order.get("totalCents")));
    }
    public void stockChange(Map<String,Object> order,String operation) {
        for(Map<String,Object> line:items(order)) {
            long product=number(line,"productId");int quantity=(int)number(line,"quantity");
            int changed;
            if("sell".equals(operation))changed=shop.sell(product,quantity);
            else if("release".equals(operation))changed=shop.release(product,quantity);
            else if("return".equals(operation))changed=shop.adjust(product,quantity);
            else throw new IllegalArgumentException("Unknown stock operation");
            check(changed==1,"库存账不一致，请联系平台核对");
        }
    }
    public void requireOpen(){BusinessAvailability.requireMall(db);}
    public List<Map<String,Object>> cart(long member){requireOpen();return db.list("select c.product_id,c.quantity,p.title,p.image,p.price,p.status,p.del_flag,coalesce(s.on_hand-s.reserved,0) available from fy_shop_cart c join fy_product p on p.product_id=c.product_id left join fy_stock s on s.product_id=c.product_id where c.member_id=? order by c.update_time desc",member).stream().map(p->{if("0".equals(text(p,"status"))&&"0".equals(text(p,"del_flag")))p.put("quote",quote(member,number(p,"product_id")));return p;}).collect(java.util.stream.Collectors.toList());}
    public void cart(long member,Map<String,Object> b){requireOpen();db.required("select member_id from fy_member where member_id=? for update",member);long product=ranged(b,"product_id",1,Long.MAX_VALUE),quantity=ranged(b,"quantity",0,99);if(quantity==0){db.update("delete from fy_shop_cart where member_id=? and product_id=?",member,product);return;}db.required("select product_id from fy_product where product_id=? and status='0' and del_flag='0'",product);check(db.count("select count(*) from fy_shop_cart where member_id=?",member)<100||db.count("select count(*) from fy_shop_cart where member_id=? and product_id=?",member,product)>0,"购物车最多100种商品");db.update("insert into fy_shop_cart(member_id,product_id,quantity) values(?,?,?) on duplicate key update quantity=values(quantity),update_time=now()",member,product,quantity);}
    public List<Map<String,Object>> offers(){requireOpen();return db.list("select o.*,p.title,p.image from fy_shop_offer o join fy_product p on p.product_id=o.product_id where o.enabled=true and o.ends_at>now() and p.status='0' and p.del_flag='0' order by o.starts_at,o.id limit 100");}
    public Map<String,Object> quote(long member,long product){requireOpen();
        Map<String,Object> p=db.required("select price from fy_product where product_id=? and status='0' and del_flag='0'",product);
        long original=((BigDecimal)p.get("price")).movePointRight(2).longValueExact(),best=original;String label="商品售价";
        for(Map<String,Object> offer:db.list("select * from fy_shop_offer where product_id=? and enabled=true and starts_at<=now() and ends_at>now() order by id",product))if(number(offer,"price_cents")<best){best=number(offer,"price_cents");label=text(offer,"name");}
        for(Map<String,Object> plan:effective(member)){if(Arrays.asList(text(plan,"shop_product_ids").split(",")).contains(String.valueOf(product))){long price=(original*number(plan,"shop_discount_bps")+5000)/10000;if(price<best){best=price;label=text(plan,"name")+"会员价";}}}
        check(best>0,"商品优惠后价格须大于零");return map("unit_cents",best,"original_cents",original,"price_label",label,"stackable",false);
    }
    public List<Map<String,Object>> effective(long member){return db.list("select p.* from fy_member_plan p where p.enabled=true and ((p.consumption_cents>0 and p.consumption_cents<=(select coalesce(sum(total_cents),0) from fy_trip_booking where member_id=? and status='COMPLETED')+(select coalesce(sum(total_cents),0) from fy_shop_order where member_id=? and order_status='COMPLETED')) or exists(select 1 from fy_member_purchase x where x.plan_id=p.id and x.member_id=? and x.status='PAID' and (x.lifetime=true or x.expires_at>now()))) order by p.rank_no desc",member,member,member);}
    public void register(Map<String,Object> order){db.update("insert ignore into fy_business_payment(payment_no,member_id,kind,business_id,amount_cents,expires_at) values(?,?,'SHOP',?,?,?)",no("SP"),order.get("memberId"),order.get("orderId"),order.get("totalCents"),order.get("expireTime"));}
    public void received(Map<String,Object> payment,String transaction){
        Map<String,Object> order=shop.lock(number(payment,"business_id"));check(order!=null,"商城订单不存在");
        long id=number(order,"orderId");
        if(!"UNPAID".equals(text(order,"status"))){db.update("insert ignore into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",no("RF"),payment.get("id"),payment.get("amount_cents"),"商城订单已取消，退回迟到付款");return;}
        stockChange(order,"sell");shop.paid(id,transaction);shop.event("paid:"+id,id,"PAID",number(payment,"amount_cents"),"payment-gateway");
    }
    public void closed(long id){Map<String,Object> order=shop.lock(id);if(order!=null&&"UNPAID".equals(text(order,"status"))){stockChange(order,"release");shop.status(id,"CANCELLED");shop.event("cancel:"+id,id,"CANCELLED",0,"verified-payment-close");}}
    public void refunded(Map<String,Object> payment,String channel){
        Map<String,Object> order=shop.lock(number(payment,"business_id"));long id=number(order,"orderId");
        if("REFUND_PENDING".equals(text(order,"status"))){stockChange(order,"return");shop.status(id,"REFUNDED");db.update("update fy_shop_refund set refund_status='SUCCESS',audit_remark='原支付渠道已确认退款' where order_id=?",id);shop.event("refunded:"+id,id,"REFUNDED",number(payment,"amount_cents"),"payment-gateway");}
    }
    public void auditRefund(long id,boolean approve,String reason,String actor){
        Map<String,Object> initial=db.required("select order_id from fy_shop_refund where refund_id=?",id);
        Map<String,Object> pay=db.required("select * from fy_business_payment where kind='SHOP' and business_id=? for update",initial.get("order_id"));
        Map<String,Object> order=shop.lock(number(initial,"order_id"));Map<String,Object> refund=db.required("select * from fy_shop_refund where refund_id=? for update",id);
        check(Arrays.asList("PENDING","REQUESTED").contains(text(refund,"refund_status"))&&"REFUND_PENDING".equals(text(order,"status")),"退款申请已处理");check(approve||reason.length()>=2,"请填写驳回原因");
        if(approve){check("PAID".equals(text(pay,"status")),"原支付未成功，不能退款");db.update("insert into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",no("RF"),pay.get("id"),pay.get("amount_cents"),"商城未发货退款");}
        else shop.status(number(order,"orderId"),"PAID");
        db.update("update fy_shop_refund set refund_status=?,audit_remark=? where refund_id=?",approve?"PROCESSING":"REJECTED",reason,id);audit(actor,"SHOP_REFUND",id,approve?"审核通过，等待原渠道退回":reason);
    }
    public void saveOffer(Map<String,Object> b,String actor){long product=ranged(b,"product_id",1,Long.MAX_VALUE),price=ranged(b,"price_cents",1,100000000);db.required("select product_id from fy_product where product_id=? and del_flag='0'",product);String name=string(b,"name",1,100);java.time.LocalDateTime start=date(b.get("starts_at")),end=date(b.get("ends_at"));check(end.isAfter(start),"优惠结束须晚于开始");
        if(b.get("id")==null)b.put("id",db.insert("insert into fy_shop_offer(product_id,name,price_cents,starts_at,ends_at,enabled) values(?,?,?,?,?,?)",product,name,price,start,end,flag(b,"enabled")));else db.update("update fy_shop_offer set product_id=?,name=?,price_cents=?,starts_at=?,ends_at=?,enabled=? where id=?",product,name,price,start,end,flag(b,"enabled"),number(b,"id"));audit(actor,"SAVE_OFFER",number(b,"id"),name);
    }
    public void subscribe(long member,boolean enabled){db.update("insert into fy_shop_subscription(member_id,enabled) values(?,?) on duplicate key update enabled=values(enabled)",member,enabled);}
    public boolean subscribed(long member){return db.count("select count(*) from fy_shop_subscription where member_id=? and enabled=true",member)>0;}
    public void promotionNotices(){if(!BusinessAvailability.enabled(db,"mallEnabled"))return;db.update("insert ignore into fy_member_notice(event_key,member_id,kind,title,body,page) select concat('sale:',o.id,':',s.member_id),s.member_id,'SALE',o.name,concat('限时价 ¥',format(o.price_cents/100,2),'，查看商品与库存'),concat('pages/mall/detail?id=',o.product_id) from fy_shop_offer o join fy_shop_subscription s on s.enabled=true join fy_member m on m.member_id=s.member_id and m.status='0' and m.del_flag='0' where o.enabled=true and o.starts_at<=now() and o.ends_at>now()");}
    public Map<String,Object> gifts(long member){return map("available",effective(member).stream().filter(p->!text(p,"gift_text").isEmpty()).map(p->map("id",p.get("id"),"name",p.get("name"),"gift_text",p.get("gift_text"))).collect(java.util.stream.Collectors.toList()),"claims",db.list("select id,plan_id,gift_text,status,remark,create_time from fy_member_gift where member_id=? order by id desc",member));}
    public void claimGift(long member,Map<String,Object> b){
        db.required("select member_id from fy_member where member_id=? for update",member);long plan=ranged(b,"plan_id",1,Long.MAX_VALUE);Map<String,Object> p=effective(member).stream().filter(x->number(x,"id")==plan).findFirst().orElseThrow(()->new com.ruoyi.common.exception.ServiceException("该会员权益尚未生效"));check(!text(p,"gift_text").isEmpty(),"该等级未配置礼包");if(db.count("select count(*) from fy_member_gift where member_id=? and plan_id=?",member,plan)>0)return;
        String recipient=string(b,"recipient",1,60),phone=string(b,"phone",11,11),address=string(b,"address",5,500);check(phone.matches("1[3-9][0-9]{9}"),"手机号格式不正确");db.update("insert into fy_member_gift(member_id,plan_id,gift_text,recipient,phone,address) values(?,?,?,?,?,?)",member,plan,p.get("gift_text"),recipient,phone,address);
    }
    public void fulfillGift(long id,String remark,String actor){check(remark.length()>=2,"请记录发放方式或物流单号");check(db.update("update fy_member_gift set status='FULFILLED',remark=? where id=? and status='PENDING'",remark,id)==1,"礼包已处理");audit(actor,"FULFILL_GIFT",id,remark);}
    private void audit(String actor,String action,long id,String detail){db.update("insert into fy_operations_audit(actor,action,business_id,detail) values(?,?,?,?)",actor,action,id,detail);}
}
