package com.ruoyi.feiying.operations;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.domain.FyVehicleRecommend;
import com.ruoyi.feiying.util.VehicleRecommendationRules;
import com.ruoyi.common.exception.ServiceException;

class VehicleRecommendationRulesTest {
    @Test void modelAndEquipmentConditionsMatchAndStopRecommendingInstalledEquipment(){
        FyVehicleRecommend rule=new FyVehicleRecommend();rule.setModelKeywords("坦克, Prado");rule.setRequiredConfigs("AT胎，绞盘");rule.setMissingConfigs("车顶架");
        FyVehicle vehicle=new FyVehicle();vehicle.setModel("Toyota PRADO 2700");vehicle.setConfigs("AT胎,绞盘");
        assertTrue(VehicleRecommendationRules.matches(rule,vehicle));vehicle.setConfigs("AT胎,绞盘,车顶架");assertFalse(VehicleRecommendationRules.matches(rule,vehicle));
        vehicle.setConfigs("AT胎");assertFalse(VehicleRecommendationRules.matches(rule,vehicle));vehicle.setConfigs("AT胎,绞盘");vehicle.setModel("轿车");assertFalse(VehicleRecommendationRules.matches(rule,vehicle));
        assertFalse(VehicleRecommendationRules.matches(rule,null));assertTrue(VehicleRecommendationRules.matches(new FyVehicleRecommend(),null));
    }
    @Test void contradictoryOrOversizedRulesAreRejected(){FyVehicleRecommend rule=new FyVehicleRecommend();rule.setRequiredConfigs("绞盘");rule.setMissingConfigs(" 绞盘 ");assertThrows(ServiceException.class,()->VehicleRecommendationRules.validate(rule));rule.setMissingConfigs("");rule.setModelKeywords("a".repeat(501));assertThrows(ServiceException.class,()->VehicleRecommendationRules.validate(rule));}
    @Test void mapperParsesAndPersistsAllThreeConditions(){
        String path="mapper/feiying/FyVehicleRecommendMapper.xml";Configuration config=new Configuration();config.getTypeAliasRegistry().registerAlias("FyVehicleRecommend",FyVehicleRecommend.class);
        new XMLMapperBuilder(getClass().getClassLoader().getResourceAsStream(path),config,path,config.getSqlFragments()).parse();
        String statement="com.ruoyi.feiying.mapper.FyVehicleRecommendMapper.insertFyVehicleRecommend";
        FyVehicleRecommend row=new FyVehicleRecommend();row.setModelKeywords("坦克");row.setRequiredConfigs("AT胎");row.setMissingConfigs("绞盘");
        String sql=config.getMappedStatement(statement).getBoundSql(row).getSql();assertTrue(sql.contains("model_keywords"));assertTrue(sql.contains("required_configs"));assertTrue(sql.contains("missing_configs"));
    }
}
