package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import com.ruoyi.feiying.service.MemberIdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Exercises the real SQL and transaction boundary with mixed booking states. */
class TripFormationDatabaseTest {
    RegressionDatabase db;
    OperationsService service;

    @BeforeEach void setup() {
        db = new RegressionDatabase();
        db.schema(
            "create table fy_trip(id bigint primary key,leader_id bigint,status varchar(24),min_people int,capacity int,manual_allowed boolean,formed_at timestamp,formed_by varchar(100),version int default 0)",
            "create table fy_trip_booking(id bigint primary key,trip_id bigint,member_id bigint,people int,status varchar(24))",
            "create table fy_operations_audit(actor varchar(50),action varchar(60),business_id bigint,detail varchar(500))",
            "create table fy_member_notice(event_key varchar(100) unique,member_id bigint,kind varchar(30),title varchar(100),body varchar(300),page varchar(200))"
        );
        db.jdbc.update("insert into fy_trip(id,leader_id,status,min_people,capacity,manual_allowed) values(1,100,'OPEN',10,25,true)");
        service = db.transactional(new OperationsService(db.store, mock(MemberIdentityService.class)));
    }

    String status() {
        return db.jdbc.queryForObject("select status from fy_trip where id=1", String.class);
    }

    @Test void eightPaidAndTwoUnpaidDoNotAutomaticallyForm() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,1,8,'PAID'),(2,1,2,2,'UNPAID')");
        service.form(1, null, null, false);
        assertEquals("OPEN", status());
        assertEquals(0, db.store.count("select count(*) from fy_operations_audit"));
        assertEquals(0, db.store.count("select count(*) from fy_member_notice"));
    }

    @Test void fullCapacityOfUnpaidHoldsDoesNotFormEvenWhenManualFormationIsAllowed() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,1,25,'UNPAID')");
        service.form(1, null, null, false);
        assertEquals("OPEN", status());
    }

    @Test void cancelledRefundedAndOtherTripPeopleCannotReachThisTripsMinimum() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,1,8,'PAID'),(2,1,2,5,'CANCELLED'),(3,1,3,5,'REFUNDED'),(4,2,4,20,'PAID')");
        service.form(1, null, null, false);
        assertEquals("OPEN", status());
    }

    @Test void confirmedPaymentReachesMinimumAndRepeatedFormationDoesNotDuplicateNotices() {
        db.jdbc.update("insert into fy_trip_booking values(1,1,1,8,'PAID'),(2,1,2,2,'UNPAID')");
        service.form(1, null, null, false);
        assertEquals("OPEN", status());
        db.jdbc.update("update fy_trip_booking set status='PAID' where id=2");
        service.form(1, null, null, false);
        service.form(1, null, null, false);
        assertEquals("FORMED", status());
        assertEquals("automatic", db.jdbc.queryForObject("select formed_by from fy_trip where id=1", String.class));
        assertEquals(1, db.store.count("select count(*) from fy_operations_audit where action='FORM_TRIP'"));
        assertEquals(3, db.store.count("select count(*) from fy_member_notice"));
    }
}
