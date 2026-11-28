package com.bistrobyte.order;

import com.bistrobyte.order.client.MenuServiceClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The order access rules, checked over HTTP with real signed JWTs. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderSecurityTest {

    static final String SECRET = "BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit";

    static String token(long userId, String role) {
        return "Bearer " + Jwts.builder()
                .subject("user" + userId).claim("userId", userId).claim("role", role)
                .issuer("bistrobyte-user-service")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 600_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Autowired
    private MockMvc mvc;

    @MockBean
    private MenuServiceClient menuServiceClient;

    @Test
    void publicStatsNeedNoToken() throws Exception {
        mvc.perform(get("/api/orders/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ordersServed").isNumber());
    }

    @Test
    void listingAllOrdersNeedsAStaffRole() throws Exception {
        mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders").header("Authorization", token(4, "ROLE_CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders").header("Authorization", token(2, "ROLE_KITCHEN"))).andExpect(status().isOk());
    }

    @Test
    void customersSeeOnlyTheirOwnOrders() throws Exception {
        String customer = token(4, "ROLE_CUSTOMER");
        mvc.perform(get("/api/orders/ORD-8844").header("Authorization", customer)).andExpect(status().isOk());
        mvc.perform(get("/api/orders/ORD-8841").header("Authorization", customer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/my").header("Authorization", customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(4));
    }

    @Test
    void customersCannotChangeStatusAndOnlyAdminCanDelete() throws Exception {
        String body = "{\"status\":\"READY\"}";
        mvc.perform(patch("/api/orders/ORD-8843/status").header("Authorization", token(4, "ROLE_CUSTOMER"))
                .contentType("application/json").content(body)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/orders/ORD-8843").header("Authorization", token(3, "ROLE_STAFF")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/orders/ORD-8843").header("Authorization", token(1, "ROLE_ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/orders/ORD-8843").header("Authorization", token(1, "ROLE_ADMIN")))
                .andExpect(status().isNotFound());
    }
}
