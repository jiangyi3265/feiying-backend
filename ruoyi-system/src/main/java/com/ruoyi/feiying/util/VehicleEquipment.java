package com.ruoyi.feiying.util;

import java.io.InputStream;
import java.util.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;

/** Versioned equipment answers; legacy clients and existing CSV data remain readable. */
public final class VehicleEquipment {
    public static class Option { public String label; public String value; }
    public static class Group { public String key; public String label; public boolean required; public List<Option> options; }
    private static final List<Group> GROUPS = load();
    private VehicleEquipment() {}
    private static List<Group> load() {
        try (InputStream in = VehicleEquipment.class.getResourceAsStream("/feiying/vehicle-equipment.json")) {
            return Collections.unmodifiableList(new ObjectMapper().readValue(in, new TypeReference<List<Group>>() {}));
        } catch (Exception e) { throw new IllegalStateException("车辆装备配置无法加载", e); }
    }
    public static List<Group> groups() { return GROUPS; }
    public static String normalize(String configs, Integer version) {
        if (version != null && version != 1) throw new ServiceException("车辆配置版本不支持", 400);
        if (configs == null && version == null) return null;
        String value = configs == null ? "" : configs.trim();
        if (value.length() > 255) throw new ServiceException("车辆配置不能超过255个字符", 400);
        Set<String> values = new LinkedHashSet<>();
        for (String item : value.split(",")) if (!item.trim().isEmpty()) values.add(item.trim());
        boolean structured = version != null || values.stream().anyMatch(item -> GROUPS.stream()
                .anyMatch(group -> group.required && item.startsWith(group.label + "：")));
        if (structured) for (Group group : GROUPS) if (group.required) {
            long count = values.stream().filter(item -> item.startsWith(group.label + "：")).count();
            long valid = group.options.stream().filter(option -> values.contains(option.value)).count();
            if (count != 1 || valid != 1) throw new ServiceException("请完整选择" + group.label + "，每项只能选择一个答案", 400);
        }
        return String.join(",", values);
    }
}
