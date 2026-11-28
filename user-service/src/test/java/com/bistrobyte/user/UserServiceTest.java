package com.bistrobyte.user;

import com.bistrobyte.user.dto.AuthRequest;
import com.bistrobyte.user.dto.AuthResponse;
import com.bistrobyte.user.dto.RegisterRequest;
import com.bistrobyte.user.dto.TokenValidationResponse;
import com.bistrobyte.user.entity.Role;
import com.bistrobyte.user.exception.LoginLockedException;
import com.bistrobyte.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class UserServiceTest {

    @Autowired
    private UserService userService;

    @Test
    void shouldAuthenticatePreSeededAdmin() {
        AuthRequest request = new AuthRequest("admin", "admin123");
        AuthResponse response = userService.login(request);

        assertNotNull(response.getToken());
        assertEquals("admin", response.getUsername());
        assertEquals(Role.ROLE_ADMIN, response.getRole());

        // Validate generated token
        TokenValidationResponse validation = userService.validateToken("Bearer " + response.getToken());
        assertTrue(validation.isValid());
        assertEquals("ROLE_ADMIN", validation.getRole());
    }

    @Test
    void shouldRegisterAndAuthenticateNewCustomer() {
        RegisterRequest registerReq = new RegisterRequest(
                "marcus_test",
                "marcus@test.com",
                "securepass",
                "Marcus Test",
                "+91 98000 99880"
        );

        AuthResponse regResponse = userService.register(registerReq);
        assertNotNull(regResponse.getToken());
        assertEquals(Role.ROLE_CUSTOMER, regResponse.getRole());

        // Login with new credentials
        AuthRequest loginReq = new AuthRequest("marcus_test", "securepass");
        AuthResponse loginResponse = userService.login(loginReq);
        assertNotNull(loginResponse.getToken());
    }

    @Test
    void tamperedTokenIsInvalid() {
        String token = userService.login(new AuthRequest("staff", "staff123")).getToken();
        // Change one character of the signature (the last part of the token).
        char last = token.charAt(token.length() - 2);
        String tampered = token.substring(0, token.length() - 2) + (last == 'A' ? 'B' : 'A') + token.charAt(token.length() - 1);
        assertFalse(userService.validateToken("Bearer " + tampered).isValid());
    }

    @Test
    void accountLocksAfterFiveWrongPasswords() {
        userService.register(new RegisterRequest("lock_test", "lock@test.com", "rightpass", null, null));
        for (int i = 0; i < 5; i++) {
            assertThrows(IllegalArgumentException.class, () -> userService.login(new AuthRequest("lock_test", "wrong")));
        }
        // Even the right password is refused while locked.
        assertThrows(LoginLockedException.class, () -> userService.login(new AuthRequest("lock_test", "rightpass")));
    }
}
