package com.sos.backend.admin.dto;

import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AdminUserResponseTest {
    @Test
    void mapsOnlyFieldsDefinedForAdminUser() {
        User user = new User("admin-user@example.test", "password-hash", "Example", "fr-MA");
        AdminUserResponse response = AdminUserResponse.from(user);
        assertEquals("admin-user@example.test", response.email());
        assertEquals("Example", response.displayName());
        assertEquals(UserStatus.ACTIVE, response.status());
        assertFalse(java.util.Arrays.stream(response.getClass().getRecordComponents())
                .anyMatch(component -> java.util.Set.of("passwordHash", "phone", "token").contains(component.getName())));
    }
}
