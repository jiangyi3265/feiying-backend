package com.ruoyi.feiying.util;
import java.util.*;
import java.util.stream.Collectors;
import com.ruoyi.feiying.domain.FyVehicle;
import com.ruoyi.feiying.domain.FyVehicleRecommend;
import com.ruoyi.common.exception.ServiceException;

public final class VehicleRecommendationRules {
    private VehicleRecommendationRules(){}
    private static Set<String> values(String raw){return Arrays.stream((raw==null?"":raw).replace('，',',').split(",")).map(String::trim).filter(x->!x.isEmpty()).collect(Collectors.toCollection(LinkedHashSet::new));}
    public static void validate(FyVehicleRecommend rule){
        for(String value:Arrays.asList(rule.getModelKeywords(),rule.getRequiredConfigs(),rule.getMissingConfigs()))if(value!=null&&value.length()>500)throw new ServiceException("车型和装备条件各不能超过500字");
        if(!Collections.disjoint(values(rule.getRequiredConfigs()),values(rule.getMissingConfigs())))throw new ServiceException("同一装备不能同时设为已有和缺少");
    }
    public static boolean matches(FyVehicleRecommend rule,FyVehicle vehicle){
        Set<String> models=values(rule.getModelKeywords()),required=values(rule.getRequiredConfigs()),missing=values(rule.getMissingConfigs());
        if(vehicle==null)return models.isEmpty()&&required.isEmpty()&&missing.isEmpty();
        String model=Objects.toString(vehicle.getModel(),"").toLowerCase(Locale.ROOT);
        if(!models.isEmpty()&&models.stream().noneMatch(v->model.contains(v.toLowerCase(Locale.ROOT))))return false;
        Set<String> equipped=values(vehicle.getConfigs());
        return equipped.containsAll(required)&&(missing.isEmpty()||missing.stream().anyMatch(v->!equipped.contains(v)));
    }
}
