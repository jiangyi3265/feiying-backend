package com.ruoyi.feiying.util;

import org.junit.jupiter.api.Test;
import com.ruoyi.common.exception.ServiceException;
import static org.junit.jupiter.api.Assertions.*;

class VehicleEquipmentTest {
    private final String none = "车台：无,绞盘：无,救援绳：无,护板：无,辅助灯光：无";
    @Test void acceptsExplicitNoAndMultipleOptionalConfigurations() {
        String value = none + ",升高1.5寸,升高2.5寸,轮胎315（35）,前越野杠,后越野杠,副油箱,备胎";
        assertEquals(value, VehicleEquipment.normalize(value, 1));
    }
    @Test void requiresAnswersInsteadOfInterpretingMissingAsNo() {
        assertThrows(ServiceException.class, () -> VehicleEquipment.normalize("车台：有", 1));
        assertThrows(ServiceException.class, () -> VehicleEquipment.normalize(null, 1));
    }
    @Test void rejectsConflictingAndInvalidAnswers() {
        assertThrows(ServiceException.class, () -> VehicleEquipment.normalize(none + ",绞盘：前绞盘", 1));
        assertThrows(ServiceException.class, () -> VehicleEquipment.normalize(none.replace("车台：无", "车台：可能有"), 1));
        assertThrows(ServiceException.class, () -> VehicleEquipment.normalize(none.replace("护板：无,", ""), null));
    }
    @Test void retainsLegacyVehicleDataForOldClients() {
        assertEquals("绞盘,护板,升高,AT轮胎", VehicleEquipment.normalize("绞盘,护板,升高,AT轮胎", null));
        assertNull(VehicleEquipment.normalize(null, null));
    }
    @Test void allCatalogChoicesFitExistingStorageAndHaveDistinctValues() {
        java.util.List<String> all = new java.util.ArrayList<>();
        for (VehicleEquipment.Group group : VehicleEquipment.groups())
            for (VehicleEquipment.Option option : group.options) all.add(option.value);
        assertEquals(all.size(), new java.util.HashSet<>(all).size());
        assertTrue(String.join(",", all).length() <= 255);
        assertEquals(5, VehicleEquipment.groups().stream().filter(group -> group.required).count());
    }
}
