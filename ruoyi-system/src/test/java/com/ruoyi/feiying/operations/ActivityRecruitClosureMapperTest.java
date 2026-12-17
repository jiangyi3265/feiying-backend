package com.ruoyi.feiying.operations;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import com.ruoyi.feiying.mapper.FyActivityMapper;
import com.ruoyi.feiying.domain.FyActivity;

class ActivityRecruitClosureMapperTest {
    RegressionDatabase db;
    FyActivityMapper mapper;
    @BeforeEach void setup() throws Exception {
        db=new RegressionDatabase();
        // This production mapper uses MySQL SYSDATE(); H2 exposes it in LEGACY mode.
        db.source.setURL(db.source.getURL().replace("MODE=MySQL","MODE=LEGACY"));
        db.schema("create table fy_activity(activity_id bigint primary key,joined int,capacity int,status varchar(1),del_flag varchar(1),recruit_status varchar(20),recruit_closed_manually tinyint not null default 0,update_by varchar(64),update_time timestamp)");
        db.jdbc.update("insert into fy_activity(activity_id,joined,capacity,status,del_flag,recruit_status) values(10,2,20,'0','0','招募中')");
        SqlSessionFactoryBean factory=new SqlSessionFactoryBean();factory.setDataSource(db.source);
        factory.setTypeAliasesPackage("com.ruoyi.feiying.domain");
        factory.setMapperLocations(new ClassPathResource("mapper/feiying/FyActivityMapper.xml"));
        mapper=new SqlSessionTemplate(factory.getObject()).getMapper(FyActivityMapper.class);
    }
    @Test void explicitClosureAtomicallyBlocksNewSeatsUntilAdminReopens() {
        assertEquals(1,mapper.setManualRecruitClosure(10L,true));
        assertEquals(1,mapper.countManualRecruitClosure(10L));
        assertEquals(0,mapper.increaseJoined(10L,1));
        assertEquals(2,db.store.count("select joined from fy_activity where activity_id=10"));
        assertEquals(1,mapper.setManualRecruitClosure(10L,false));
        assertEquals(0,mapper.countManualRecruitClosure(10L));
        assertEquals(1,mapper.increaseJoined(10L,1));
        assertEquals(3,db.store.count("select joined from fy_activity where activity_id=10"));
    }
    @Test void staleAutomaticRefreshCannotOverwriteManualClosureButCanRefreshAutomaticClosure() {
        // A capacity calculation may have been made from an older snapshot before admin closure.
        FyActivity staleUpdate=new FyActivity();staleUpdate.setActivityId(10L);
        staleUpdate.setRecruitStatus("即将满员");staleUpdate.setUpdateBy("app:1");staleUpdate.setUpdateTime(new java.util.Date());
        db.jdbc.update("update fy_activity set recruit_status='已结束',recruit_closed_manually=1,update_by='admin' where activity_id=10");
        assertEquals(0,mapper.updateRecruitStatusAutomatically(staleUpdate));
        assertEquals("已结束",db.store.required("select recruit_status from fy_activity where activity_id=10").get("recruit_status"));
        assertEquals("admin",db.store.required("select update_by from fy_activity where activity_id=10").get("update_by"));
        mapper.setManualRecruitClosure(10L,false);
        assertEquals(1,mapper.updateRecruitStatusAutomatically(staleUpdate));
        assertEquals("即将满员",db.store.required("select recruit_status from fy_activity where activity_id=10").get("recruit_status"));
    }
}
