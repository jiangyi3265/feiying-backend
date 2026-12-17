package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import com.ruoyi.feiying.service.MemberIdentityService;

class BirthdayNoticesTest {
    RegressionDatabase db;BirthdayNotices birthday;MockEnvironment env;
    @BeforeEach void setup(){db=new RegressionDatabase();db.schema(
        "create table fy_member(member_id bigint primary key,birthday date,status varchar(1),del_flag varchar(1))",
        "create table fy_member_notice(event_key varchar(120) primary key,member_id bigint,kind varchar(24),title varchar(100),body varchar(500),page varchar(100))");
        env=new MockEnvironment();birthday=new BirthdayNotices(db.store,new OperationsService(db.store,mock(MemberIdentityService.class)),env);
    }
    @Test void leapBirthdaysRunOncePerYearAndExcludeInactiveMembers(){
        db.jdbc.update("insert into fy_member values(1,'2000-02-29','0','0'),(2,'1990-02-28','0','0'),(3,'2000-02-29','1','0'),(4,'2000-02-29','0','2')");
        birthday.generate(LocalDate.of(2027,2,28));birthday.generate(LocalDate.of(2027,2,28));assertEquals(2,db.store.count("select count(*) from fy_member_notice"));
        birthday.generate(LocalDate.of(2028,2,28));assertEquals(3,db.store.count("select count(*) from fy_member_notice"));
        birthday.generate(LocalDate.of(2028,2,29));assertEquals(4,db.store.count("select count(*) from fy_member_notice"));
    }
    @Test void batchBoundaryDoesNotSkipMembers(){
        for(int id=1;id<=501;id++)db.jdbc.update("insert into fy_member values(?,'2000-09-26','0','0')",id);
        birthday.generate(LocalDate.of(2026,9,26));birthday.generate(LocalDate.of(2026,9,26));assertEquals(501,db.store.count("select count(*) from fy_member_notice"));
    }
    @Test void scheduledJobStaysOffUntilOperationsEnabled(){
        db.store.update("insert into fy_member values(1,?,'0','0')",OperationsValues.now().toLocalDate());birthday.tick();assertEquals(0,db.store.count("select count(*) from fy_member_notice"));
        env.withProperty("FEIYING_OPERATIONS_ENABLED","true");birthday.tick();assertEquals(1,db.store.count("select count(*) from fy_member_notice"));
    }
}
