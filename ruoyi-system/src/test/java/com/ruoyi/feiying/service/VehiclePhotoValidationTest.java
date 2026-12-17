package com.ruoyi.feiying.service;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.domain.FyVehicle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VehiclePhotoValidationTest {
    private final BusinessValidator validator = new BusinessValidator();

    @Test void adminCreateAndEditRequireAPhoto() {
        FyVehicle vehicle = new FyVehicle();
        for (String image : new String[]{null, "", "   ", "invalid"}) {
            vehicle.setImage(image);
            assertThrows(ServiceException.class, () -> validator.validate(vehicle, true));
            assertThrows(ServiceException.class, () -> validator.validate(vehicle, false));
        }
        vehicle.setImage("https://example.org/vehicle.jpg");
        assertDoesNotThrow(() -> validator.validate(vehicle, false));
    }
}
