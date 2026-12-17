package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

class OfflineOrderAccessTest {
    RegressionDatabase db;OperationsService service;
    @BeforeEach void setup(){
        db=new RegressionDatabase();db.schema(
            "create table fy_activity(activity_id bigint primary key,title varchar(100),image varchar(100),status varchar(1),del_flag varchar(1))",
            "create table fy_member(member_id bigint primary key,nick_name varchar(100),real_name varchar(100),phone varchar(20),withdrawable decimal(18,2),status varchar(1),del_flag varchar(1))",
            "create table fy_trip(id bigint primary key,activity_id bigint,leader_id bigint,status varchar(24),deadline timestamp,start_at timestamp,end_at timestamp,capacity int,rules_json varchar(4000),support_json varchar(100),contract_text varchar(100),settlement_bps int)",
            "create table fy_trip_booking(id bigint primary key,booking_no varchar(40),trip_id bigint,member_id bigint,request_id varchar(64),mode varchar(20),people int,total_cents bigint,status varchar(24),roster_cipher varchar(100),rules_snapshot varchar(4000),contract_snapshot varchar(100),contact_name varchar(100),phone varchar(20),active_key varchar(100))",
            "create table fy_trip_cancel_request(booking_id bigint)",
            "create table fy_trip_refund_request(booking_id bigint,status varchar(24))",
            "create table fy_reward_task(booking_id bigint,member_id bigint,kind varchar(24),amount_cents bigint,status varchar(24),due_at timestamp,reason varchar(500))",
            "create table fy_business_payment(id bigint,payment_no varchar(100),business_id bigint,kind varchar(24),status varchar(24),amount_cents bigint,paid_at timestamp)",
            "create table fy_business_refund(payment_id bigint,refund_no varchar(100),status varchar(24),amount_cents bigint,error_message varchar(500))",
            "create table fy_trip_review(id bigint,booking_id bigint,trip_id bigint,leader_id bigint,experience_score int,service_score int,skill_score int,content varchar(500),create_time timestamp,visible boolean,deleted boolean)",
            "create table fy_leader(member_id bigint,name varchar(100),experience varchar(100),rescue_experience varchar(100),status varchar(24))",
            "create table fy_trip_completion(trip_id bigint,status varchar(24),create_time timestamp)",
            "create table fy_operations_audit(actor varchar(100),action varchar(50),business_id bigint,detail varchar(500))");
        db.store.update("insert into fy_activity values(7,'拉萨行程','','0','0')");
        for(long member:new long[]{1,2,10,11})db.store.update("insert into fy_member values(?,'会员','会员','13800000000',0,'0','0')",member);
        for(long leader:new long[]{10,11})db.store.update("insert into fy_leader values(?,'领队','','','APPROVED')",leader);
        db.store.update("insert into fy_trip values(9,7,10,'FORMED',?,?,?,4,?,'[]','internal',5000)",now().plusDays(1),now().plusDays(2),now().plusDays(3),json(map("referral_bps",500,"gather_name","集合点")));
        db.store.update("alter table fy_trip add drive_cents bigint not null default 30000");
        db.store.update("alter table fy_trip add ride_cents bigint not null default 30000");
        db.store.update("insert into fy_trip_booking values(21,'TEST-ORDER',9,1,'original-request','RIDE',1,30000,'PAID','cipher','{}','原始合同条款','测试联系人','13800000000','private')");
        db.store.update("insert into fy_trip_refund_request values(21,'PENDING')");
        MemberIdentityService identity=mock(MemberIdentityService.class);when(identity.decrypt("cipher")).thenReturn("[]");service=new OperationsService(db.store,identity);
    }
    void offline(){db.store.update("update fy_activity set status='1' where activity_id=7");}
    @SuppressWarnings("unchecked")
    @Test void ownerCanReadOrderSnapshotAndRefundAfterUnpublishOrSoftDelete(){
        for(String deleted:new String[]{"0","2"}){
            db.store.update("update fy_activity set status='1',del_flag=? where activity_id=7",deleted);
            Map<String,Object> booking=service.booking(1,21),trip=(Map<String,Object>)booking.get("trip");
            assertEquals("原始合同条款",booking.get("contract_snapshot"));assertNotNull(booking.get("refund_request"));assertEquals(false,trip.get("can_book"));
            assertFalse(booking.containsKey("roster_cipher"));assertFalse(booking.containsKey("active_key"));assertFalse(trip.containsKey("settlement_bps"));
            assertFalse(((Map<?,?>)trip.get("rules")).containsKey("referral_bps"));
        }
    }
    @Test void ownedOfflineOrderStillExportsItsOriginalContract() throws Exception {
        offline();byte[] bytes=new LocalContracts(db.store,service,null,new ContractPdf()).forMember(1,21);
        try(PDDocument pdf=Loader.loadPDF(bytes)){assertTrue(new PDFTextStripper().getText(pdf).contains("原始合同条款"));}
    }
    @Test void otherMemberCannotReadOrderOrExportContract(){
        offline();assertThrows(ServiceException.class,()->service.booking(2,21));
        assertThrows(ServiceException.class,()->new LocalContracts(db.store,service,null,new ContractPdf()).forMember(2,21));
    }
    @Test void onlyAssignedLeaderCanManageOfflineTrip(){
        offline();
        String roster=json(service.leaderTrip(10,9).get("bookings"));
        assertTrue(roster.contains("*******0000")&&roster.contains("测**"));
        assertFalse(roster.contains("测试联系人")||roster.contains("13800000000")||roster.contains("TEST-ORDER"));
        assertEquals("13800000000",service.booking(1,21).get("phone"));
        db.store.update("update fy_trip_booking set phone='invalid-12345',contact_name='张某' where id=21");
        assertFalse(json(service.leaderTrip(10,9).get("bookings")).contains("invalid-12345"));
        assertThrows(ServiceException.class,()->service.leaderTrip(11,9));
    }
    @Test void publicTripAndNewBookingsStillRejectOfflineActivity(){
        assertEquals(true,service.trip(9).get("can_book"));offline();
        assertThrows(ServiceException.class,()->service.trip(9));assertTrue(service.trips(7L).isEmpty());
        assertThrows(ServiceException.class,()->service.createBooking(2,map("trip_id",9,"request_id","new-request","mode","RIDE")));
        assertEquals(1,db.store.count("select count(*) from fy_trip_booking"));
    }
}
