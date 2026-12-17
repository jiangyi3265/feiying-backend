package com.ruoyi.feiying.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.ruoyi.common.utils.PasswordPolicy;
import com.ruoyi.common.exception.ServiceException;

class PasswordPolicyTest {
    @Test void rejectsNullBlankShortAndLong() {
        for(String value:new String[]{null,"","     ","a","123456789012345678901"})
            assertThrows(ServiceException.class,()->PasswordPolicy.requireValid(value));
    }
    @Test void acceptsExistingLoginBoundaries() {
        assertDoesNotThrow(()->PasswordPolicy.requireValid("12345"));
        assertDoesNotThrow(()->PasswordPolicy.requireValid("12345678901234567890"));
    }
}
