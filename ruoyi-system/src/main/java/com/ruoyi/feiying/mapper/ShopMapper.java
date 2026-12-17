package com.ruoyi.feiying.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

/** Fixed SQL only; all input values are bound parameters. */
public interface ShopMapper {
    @Select("select product_id productId,title,image,quantity,unit_cents unitCents,total_cents totalCents from fy_shop_order_item where order_id=#{id} order by product_id") List<Map<String,Object>> items(Long id);
    @Insert("insert into fy_shop_order_item(order_id,product_id,title,image,quantity,unit_cents,total_cents) values(#{orderId},#{productId},#{title},#{image},#{quantity},#{unitCents},#{totalCents})") int addItem(Map<String,Object> item);
    String ORDER = "select order_id orderId,order_no orderNo,member_id memberId,product_id productId,request_id requestId,product_title title,product_image image,quantity,unit_cents unitCents,total_cents totalCents,order_status status,recipient,phone,address,carrier,tracking_no trackingNo,transaction_id transactionId,expire_time expireTime,create_time createTime from fy_shop_order";
    @Select("select product_id productId,title,image,price from fy_product where product_id=#{id} and status='0' and del_flag='0' for update") Map<String,Object> product(Long id);
    @Insert("insert ignore into fy_stock(product_id) values(#{id})") int initStock(Long id);
    @Select("select product_id productId,on_hand onHand,reserved,on_hand-reserved available from fy_stock where product_id=#{id}") Map<String,Object> stock(Long id);
    @Select("select product_id productId,on_hand onHand,reserved,on_hand-reserved available from fy_stock where product_id=#{id} for update") Map<String,Object> lockStock(Long id);
    @Select("select product_id productId,delta,reason from fy_stock_movement where event_key=#{key}") Map<String,Object> movement(String key);
    @Update("update fy_stock set on_hand=on_hand+#{delta},update_time=now() where product_id=#{id} and on_hand+#{delta} between reserved and 10000000") int adjust(@Param("id") Long id,@Param("delta") int delta);
    @Insert("insert into fy_stock_movement(event_key,product_id,delta,reason,operator_name) values(#{key},#{id},#{delta},#{reason},#{operator})") int movementAdd(@Param("key") String key,@Param("id") Long id,@Param("delta") int delta,@Param("reason") String reason,@Param("operator") String operator);
    @Update("update fy_stock set reserved=reserved+#{qty},update_time=now() where product_id=#{id} and on_hand-reserved>=#{qty}") int reserve(@Param("id") Long id,@Param("qty") int qty);
    @Update("update fy_stock set reserved=reserved-#{qty},update_time=now() where product_id=#{id} and reserved>=#{qty}") int release(@Param("id") Long id,@Param("qty") int qty);
    @Update("update fy_stock set on_hand=on_hand-#{qty},reserved=reserved-#{qty},update_time=now() where product_id=#{id} and reserved>=#{qty}") int sell(@Param("id") Long id,@Param("qty") int qty);
    @Select(ORDER+" where member_id=#{memberId} and request_id=#{requestId}") Map<String,Object> byRequest(@Param("memberId") Long memberId,@Param("requestId") String requestId);
    @Select(ORDER+" where order_id=#{id}") Map<String,Object> get(Long id);
    @Select(ORDER+" where order_id=#{id} for update") Map<String,Object> lock(Long id);
    @Select(ORDER+" where order_no=#{no} for update") Map<String,Object> lockByNo(String no);
    @Select(ORDER+" where order_status='UNPAID' and expire_time<now() order by order_id limit 100 for update skip locked") List<Map<String,Object>> expired();
    @Select("<script>"+ORDER+" where 1=1 <if test='memberId != null'>and member_id=#{memberId}</if><if test='status != null'>and order_status=#{status}</if> order by order_id desc limit #{limit} offset #{offset}</script>") List<Map<String,Object>> list(@Param("memberId") Long memberId,@Param("status") String status,@Param("offset") int offset,@Param("limit") int limit);
    @Select("<script>select count(*) from fy_shop_order where 1=1 <if test='memberId != null'>and member_id=#{memberId}</if><if test='status != null'>and order_status=#{status}</if></script>") int count(@Param("memberId") Long memberId,@Param("status") String status);
    @Insert("insert into fy_shop_order(order_no,member_id,request_id,product_id,product_title,product_image,quantity,unit_cents,total_cents,recipient,phone,address,expire_time) values(#{orderNo},#{memberId},#{requestId},#{productId},#{title},#{image},#{quantity},#{unitCents},#{totalCents},#{recipient},#{phone},#{address},date_add(now(),interval 30 minute))") @Options(useGeneratedKeys=true,keyProperty="orderId") int create(Map<String,Object> order);
    @Update("update fy_shop_order set order_status=#{status},update_time=now() where order_id=#{id}") int status(@Param("id") Long id,@Param("status") String status);
    @Update("update fy_shop_order set order_status='PAID',transaction_id=#{transactionId},paid_time=now(),update_time=now() where order_id=#{id}") int paid(@Param("id") Long id,@Param("transactionId") String transactionId);
    @Update("update fy_shop_order set order_status='SHIPPED',carrier=#{carrier},tracking_no=#{tracking},shipped_time=now(),update_time=now() where order_id=#{id}") int ship(@Param("id") Long id,@Param("carrier") String carrier,@Param("tracking") String tracking);
    @Update("update fy_shop_order set order_status='COMPLETED',completed_time=now(),update_time=now() where order_id=#{id}") int complete(Long id);
    @Insert("insert into fy_commerce_event(event_key,order_id,event_type,amount_cents,operator_name) values(#{key},#{id},#{type},#{cents},#{operator})") int event(@Param("key") String key,@Param("id") Long id,@Param("type") String type,@Param("cents") long cents,@Param("operator") String operator);
    @Select("select refund_id refundId,refund_no refundNo,order_id orderId,amount_cents amountCents,reason,refund_status status,audit_remark auditRemark from fy_shop_refund where order_id=#{id}") Map<String,Object> refund(Long id);
    @Insert("insert into fy_shop_refund(refund_no,order_id,member_id,amount_cents,reason) values(#{no},#{id},#{member},#{cents},#{reason})") int refundCreate(@Param("no") String no,@Param("id") Long id,@Param("member") Long member,@Param("cents") long cents,@Param("reason") String reason);
}
