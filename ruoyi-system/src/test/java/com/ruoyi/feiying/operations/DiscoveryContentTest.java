package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;

class DiscoveryContentTest {
    RegressionDatabase db;DiscoveryContent service;
    @BeforeEach void setup(){db=new RegressionDatabase();db.schema(
        "create table fy_activity(activity_id bigint primary key,status varchar(1),del_flag varchar(1))",
        "create table fy_discover_content(id bigint auto_increment primary key,kind varchar(20),title varchar(100),image varchar(500),activity_id bigint,order_num int,enabled boolean)",
        "create table fy_favorite(target_type varchar(20),target_id bigint)");db.jdbc.update("insert into fy_activity values(1,'0','0'),(2,'1','0'),(3,'0','2')");service=new DiscoveryContent(db.store);}
    Map<String,Object> content(long activity,int order,String kind){return map("kind",kind,"title","示例标题","image","/profile/upload/demo.jpg","activity_id",activity,"order_num",order,"enabled",true);}
    @Test void onlyEnabledContentOnLiveActivitiesIsPublishedInConfiguredOrder(){
        service.save(content(1,2,"BANNER"));service.save(content(1,1,"RECAP"));service.save(content(2,0,"BANNER"));
        Map<String,Object> disabled=content(1,0,"BANNER");disabled.put("enabled",false);service.save(disabled);
        assertEquals(2,service.published().size());assertEquals("RECAP",text(service.published().get(0),"kind"));
        db.jdbc.update("update fy_activity set status='1' where activity_id=1");assertTrue(service.published().isEmpty());
    }
    @Test void invalidTargetsAndSchemesAreRejectedAndHeatUsesActivityFavorites(){
        assertThrows(ServiceException.class,()->service.save(content(3,1,"RECAP")));assertThrows(ServiceException.class,()->service.save(content(1,1,"OTHER")));
        Map<String,Object> unsafe=content(1,0,"BANNER");unsafe.put("image","javascript:alert(1)");assertThrows(ServiceException.class,()->service.save(unsafe));
        db.jdbc.update("insert into fy_favorite values('activity',1),('activity',1),('product',1)");assertEquals(2L,service.heat().get(1L));
    }
}
