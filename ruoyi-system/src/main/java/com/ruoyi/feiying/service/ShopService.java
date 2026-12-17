package com.ruoyi.feiying.service;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyMember;
import com.ruoyi.feiying.domain.dto.ShopOrderRequest;
import com.ruoyi.feiying.mapper.FyMemberMapper;
import com.ruoyi.feiying.mapper.ShopMapper;

@Service
public class ShopService {
    @Autowired private ShopMapper shop;
    @Autowired private com.ruoyi.feiying.operations.ShopOperations commerce;
    @Autowired private com.ruoyi.feiying.operations.OperationsStore operations;
    @Autowired private FyMemberMapper members;
    private static final Set<String> STATUSES = new HashSet<>(Arrays.asList("UNPAID","PAID","SHIPPED","COMPLETED","CANCELLED","REFUND_PENDING","REFUNDED"));

    public static long cents(BigDecimal amount) {
        try {
            long value=amount.movePointRight(2).longValueExact();
            if(value<=0 || value>Integer.MAX_VALUE) throw new ArithmeticException();
            return value;
        } catch (ArithmeticException|NullPointerException e) { throw new ServiceException("商品价格不合法"); }
    }
    private void active(Long id) {
        FyMember member=members.selectFyMemberByMemberId(id);
        if(member==null || !"0".equals(member.getStatus())) throw new ServiceException("账号不可用，请重新登录",401);
    }
    private static long number(Map<String,Object> row,String key) { return ((Number)row.get(key)).longValue(); }
    private static String text(Map<String,Object> row,String key) { return Objects.toString(row.get(key),""); }
    private static void check(boolean condition,String message) { if(!condition) throw new ServiceException(message,409); }
    private Map<String,Object> require(Long id,Long member,boolean lock) {
        if(member!=null) active(member);
        Map<String,Object> order=lock?shop.lock(id):shop.get(id);
        if(order==null || member!=null && number(order,"memberId")!=member) throw new ServiceException("订单不存在",404);
        return order;
    }
    public Map<String,Object> stock(Long id) {
        Map<String,Object> result=shop.stock(id);
        if(result==null) { result=new LinkedHashMap<>(); result.put("productId",id); result.put("onHand",0); result.put("reserved",0); result.put("available",0); }
        return result;
    }
    /** No gateway can create a prepay session until the payment integration is enabled.
     * Before enabling one, expiration must close/query that gateway first. */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=60000,initialDelay=60000)
    @Transactional
    public void expireUnpaid() {
        for(Map<String,Object> order:shop.expired()) {
            if(operations.count("select count(*) from fy_business_payment where kind='SHOP' and business_id=?",order.get("orderId"))>0)continue;
            long id=number(order,"orderId");
            commerce.stockChange(order,"release");
            shop.status(id,"CANCELLED"); shop.event("cancel:"+id,id,"EXPIRED",0,"order-expiration");
        }
    }
    @Transactional
    public Map<String,Object> adjust(Long productId,int delta,String key,String reason,String operator) {
        check(delta!=0 && Math.abs((long)delta)<=1000000,"库存变动须为非零整数且不超过100万");
        validateText(key,8,64,"库存操作标识"); validateText(reason,1,200,"调整原因");
        check(shop.product(productId)!=null,"商品不存在或未上架");
        shop.initStock(productId); shop.lockStock(productId);
        Map<String,Object> existing=shop.movement(key);
        if(existing!=null) {
            check(number(existing,"productId")==productId && number(existing,"delta")==delta && text(existing,"reason").equals(reason.trim()),"操作标识已被其他库存调整使用");
            return stock(productId);
        }
        check(shop.adjust(productId,delta)==1,"调整后库存不能低于已锁定数量，或超过库存上限");
        shop.movementAdd(key,productId,delta,reason.trim(),operator); return stock(productId);
    }
    @Transactional
    public Map<String,Object> create(Long member,ShopOrderRequest request) {
        commerce.requireOpen();
        members.lockMember(member); active(member);
        Map<String,Object> existing=shop.byRequest(member,request.requestId);
        if(existing!=null) {
            check(shop.items(number(existing,"orderId")).isEmpty() && number(existing,"productId")==request.productId && number(existing,"quantity")==request.quantity
                && text(existing,"recipient").equals(request.recipient.trim()) && text(existing,"phone").equals(request.phone)
                && text(existing,"address").equals(request.address.trim()),"同一次提交不能更改商品或收货资料");
            return detail(number(existing,"orderId"),member);
        }
        Map<String,Object> product=shop.product(request.productId); check(product!=null,"商品不存在或已下架");
        long unit=((Number)commerce.quote(member,request.productId).get("unit_cents")).longValue(); if(request.quotedUnitCents!=null)check(request.quotedUnitCents==unit,"价格已更新，请刷新订单页面后确认");long total=Math.multiplyExact(unit,request.quantity);
        check(total<=Integer.MAX_VALUE,"订单金额超出支付范围");
        shop.initStock(request.productId);
        check(shop.reserve(request.productId,request.quantity)==1,"库存不足，请减少数量或稍后再试");
        Map<String,Object> order=new LinkedHashMap<>();
        order.put("orderNo",UUID.randomUUID().toString().replace("-","")); order.put("memberId",member);
        order.put("requestId",request.requestId); order.put("productId",request.productId); order.put("title",product.get("title")); order.put("image",product.get("image"));
        order.put("quantity",request.quantity); order.put("unitCents",unit); order.put("totalCents",total);
        order.put("recipient",request.recipient.trim()); order.put("phone",request.phone); order.put("address",request.address.trim());
        shop.create(order); long id=number(order,"orderId"); commerce.register(shop.get(id));operations.update("update fy_shop_cart set quantity=greatest(0,quantity-?) where member_id=? and product_id=?",request.quantity,member,request.productId);operations.update("delete from fy_shop_cart where member_id=? and quantity=0",member); shop.event("create:"+id,id,"CREATED",total,"member:"+member);
        return detail(id,member);
    }
    @Transactional
    public Map<String,Object> createBasket(Long member,com.ruoyi.feiying.domain.dto.ShopBasketRequest request) {
        commerce.requireOpen();
        members.lockMember(member); active(member);
        check(request.items!=null&&!request.items.isEmpty()&&request.items.size()<=20,"请选择1至20种商品");
        List<com.ruoyi.feiying.domain.dto.ShopBasketRequest.Item> items=new ArrayList<>(request.items);
        Set<Long> products=new HashSet<>();
        for(com.ruoyi.feiying.domain.dto.ShopBasketRequest.Item item:items)
            check(item!=null&&item.productId!=null&&item.productId>0&&item.quotedUnitCents!=null&&item.quotedUnitCents>0&&item.quantity>=1&&item.quantity<=99&&products.add(item.productId),"商品或数量不合法，请勿重复选择同一商品");
        items.sort(Comparator.comparing(p->p.productId));
        Map<String,Object> existing=shop.byRequest(member,request.requestId);
        if(existing!=null) {
            List<Map<String,Object>> saved=shop.items(number(existing,"orderId"));
            check(saved.size()==items.size()&&text(existing,"recipient").equals(request.recipient.trim())&&text(existing,"phone").equals(request.phone)&&text(existing,"address").equals(request.address.trim()),"同一次提交不能更改商品或收货资料");
            for(int i=0;i<items.size();i++) check(number(saved.get(i),"productId")==items.get(i).productId&&number(saved.get(i),"quantity")==items.get(i).quantity&&Objects.equals(number(saved.get(i),"unitCents"),items.get(i).quotedUnitCents),"同一次提交不能更改商品或价格");
            return detail(number(existing,"orderId"),member);
        }
        List<Map<String,Object>> lines=new ArrayList<>(); long total=0;int quantity=0;
        // Lock products and their stock in one stable order. Any failure rolls back every reservation.
        for(com.ruoyi.feiying.domain.dto.ShopBasketRequest.Item item:items) {
            Map<String,Object> product=shop.product(item.productId);check(product!=null,"商品不存在或已下架");
            long unit=((Number)commerce.quote(member,item.productId).get("unit_cents")).longValue();
            check(Objects.equals(item.quotedUnitCents,unit),"价格已更新，请刷新订单页面后确认");
            long amount=Math.multiplyExact(unit,item.quantity); total=Math.addExact(total,amount);quantity+=item.quantity;
            check(total<=Integer.MAX_VALUE,"订单金额超出支付范围");
            shop.initStock(item.productId);check(shop.reserve(item.productId,item.quantity)==1,"库存不足，请刷新购物车");
            Map<String,Object> line=new LinkedHashMap<>();line.put("productId",item.productId);line.put("title",product.get("title"));line.put("image",product.get("image"));line.put("quantity",item.quantity);line.put("unitCents",unit);line.put("totalCents",amount);lines.add(line);
        }
        Map<String,Object> order=new LinkedHashMap<>(lines.get(0));
        String firstTitle=text(order,"title");
        order.put("title",lines.size()>1?firstTitle.substring(0,Math.min(170,firstTitle.length()))+" 等"+lines.size()+"种商品":firstTitle);
        order.put("orderNo",UUID.randomUUID().toString().replace("-",""));order.put("requestId",request.requestId);order.put("memberId",member);
        order.put("quantity",quantity);order.put("totalCents",total);order.put("recipient",request.recipient.trim());order.put("phone",request.phone);order.put("address",request.address.trim());
        shop.create(order);long id=number(order,"orderId");
        for(Map<String,Object> line:lines) {
            line.put("orderId",id);shop.addItem(line);
            operations.update("update fy_shop_cart set quantity=greatest(0,quantity-?) where member_id=? and product_id=?",line.get("quantity"),member,line.get("productId"));
        }
        operations.update("delete from fy_shop_cart where member_id=? and quantity=0",member);
        commerce.register(shop.get(id));shop.event("create:"+id,id,"CREATED",total,"member:"+member);
        return detail(id,member);
    }
    public Map<String,Object> list(Long member,String status,int page,int size) {
        if(member!=null) active(member);
        if(status!=null && status.isEmpty()) status=null;
        if(status!=null && !STATUSES.contains(status)) throw new ServiceException("订单状态不合法");
        if(page<1 || page>100000 || size<1 || size>100) throw new ServiceException("分页参数不合法");
        List<Map<String,Object>> rows=shop.list(member,status,(page-1)*size,size);
        for(Map<String,Object> row:rows)row.put("items",commerce.items(row));
        Map<String,Object> data=new LinkedHashMap<>(); data.put("rows",rows); data.put("total",shop.count(member,status)); return data;
    }
    public Map<String,Object> detail(Long id,Long member) { Map<String,Object> order=require(id,member,false); order.put("refund",shop.refund(id)); order.put("items",commerce.items(order)); return order; }
    @Transactional
    public Map<String,Object> cancel(Long id,Long member) {
        Map<String,Object> initial=require(id,member,false);
        if("CANCELLED".equals(text(initial,"status")))return detail(id,member);
        check("UNPAID".equals(text(initial,"status")),"仅待付款订单可以取消");
        operations.required("select id from fy_business_payment where kind='SHOP' and business_id=? for update",id);
        check(operations.count("select count(*) from fy_business_payment where kind='SHOP' and business_id=? and status='UNPAID'",id)==1,"支付已发起，请通过订单取消入口核对渠道后取消");
        Map<String,Object> order=require(id,member,true); String status=text(order,"status");
        if("CANCELLED".equals(status)) return detail(id,member);
        check("UNPAID".equals(status),"仅待付款订单可以取消");
        commerce.stockChange(order,"release");
        shop.status(id,"CANCELLED"); shop.event("cancel:"+id,id,"CANCELLED",0,"member:"+member); return detail(id,member);
    }
    /** Only a verified gateway notification/query may invoke this, never a client/admin status form. */
    @Transactional
    public void recordPayment(String orderNo,String transactionId,long paidCents) {
        validateText(transactionId,1,80,"支付交易号");
        Map<String,Object> order=shop.lockByNo(orderNo); check(order!=null,"订单不存在");
        check(number(order,"totalCents")==paidCents,"支付金额不一致");
        if(order.get("transactionId")!=null) { check(text(order,"transactionId").equals(transactionId),"支付交易号冲突"); return; }
        check("UNPAID".equals(text(order,"status")),"当前订单不可收款，需要核对渠道订单");
        long id=number(order,"orderId");
        commerce.stockChange(order,"sell");
        shop.paid(id,transactionId); shop.event("paid:"+id,id,"PAID",paidCents,"payment-gateway");
    }
    @Transactional
    public Map<String,Object> ship(Long id,String carrier,String tracking,String operator) {
        validateText(carrier,1,80,"物流公司"); validateText(tracking,1,80,"物流单号");
        Map<String,Object> order=require(id,null,true);
        if("SHIPPED".equals(text(order,"status"))) { check(text(order,"carrier").equals(carrier.trim()) && text(order,"trackingNo").equals(tracking.trim()),"重复发货的物流信息不一致"); return detail(id,null); }
        check("PAID".equals(text(order,"status")),"只有已付款且未申请退款的订单可以发货");
        shop.ship(id,carrier.trim(),tracking.trim()); shop.event("ship:"+id,id,"SHIPPED",0,operator); return detail(id,null);
    }
    @Transactional
    public Map<String,Object> complete(Long id,Long member) {
        Map<String,Object> order=require(id,member,true);
        if("COMPLETED".equals(text(order,"status"))) return detail(id,member);
        check("SHIPPED".equals(text(order,"status")),"订单尚未发货");
        shop.complete(id); shop.event("complete:"+id,id,"COMPLETED",0,"member:"+member); return detail(id,member);
    }
    @Transactional
    public Map<String,Object> refund(Long id,Long member,String reason) {
        validateText(reason,1,200,"退款原因"); Map<String,Object> order=require(id,member,true);
        Map<String,Object> existing=shop.refund(id); if(existing!=null&&!"REJECTED".equals(text(existing,"status"))) return existing;
        check("PAID".equals(text(order,"status")),"当前仅支持未发货订单申请退款，其他售后请联系商家");
        if(existing!=null){operations.update("update fy_shop_refund set refund_status='PENDING',reason=?,audit_remark=null where order_id=?",reason.trim(),id);shop.status(id,"REFUND_PENDING");return shop.refund(id);}
        shop.refundCreate("FYRF"+UUID.randomUUID().toString().replace("-",""),id,member,number(order,"totalCents"),reason.trim());
        shop.status(id,"REFUND_PENDING"); shop.event("refund-request:"+id,id,"REFUND_REQUESTED",number(order,"totalCents"),"member:"+member); return shop.refund(id);
    }
    public static void validateText(String value,int min,int max,String label) { if(value==null || value.trim().length()<min || value.length()>max) throw new ServiceException(label+"长度不合法"); }
}
