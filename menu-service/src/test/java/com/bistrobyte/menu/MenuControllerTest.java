package com.bistrobyte.menu;

import com.bistrobyte.menu.dto.AvailabilityUpdateRequest;
import com.bistrobyte.menu.dto.MenuItemRequest;
import com.bistrobyte.menu.entity.Category;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Menu CRUD and its role rules, tested over HTTP with real signed JWTs. */
@SpringBootTest
@AutoConfigureMockMvc
class MenuControllerTest {

    /** Same development secret as application.yml; tests sign tokens exactly like user-service does. */
    static final String SECRET = "BistroByteSuperSecretJwtKeyForRestaurantManagementSystem2026Secure256Bit";

    static String token(String role) {
        return token(role, SECRET, 600_000);
    }

    static String token(String role, String secret, long validForMs) {
        return "Bearer " + Jwts.builder()
                .subject(role.toLowerCase())
                .claim("userId", 1)
                .claim("role", role)
                .issuer("bistrobyte-user-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + validForMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String dish(String code) throws Exception {
        return objectMapper.writeValueAsString(new MenuItemRequest(
                code, "Truffle Khichdi " + code, "Slow-cooked rice and lentils, shaved truffle",
                520.0, Category.MAINS, 15, true));
    }

    @Test
    void anyoneCanBrowseTheMenu() throws Exception {
        mockMvc.perform(get("/api/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(header().string("X-Served-By", "menu-service:8082"));
    }

    @Test
    void creatingADishWithoutATokenIs401() throws Exception {
        mockMvc.perform(post("/api/menu").contentType(MediaType.APPLICATION_JSON).content(dish("t1")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotCreateADish() throws Exception {
        mockMvc.perform(post("/api/menu").header("Authorization", token("ROLE_CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t2")))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffCanCreateADish() throws Exception {
        mockMvc.perform(post("/api/menu").header("Authorization", token("ROLE_STAFF"))
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t3")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Truffle Khichdi t3"))
                .andExpect(jsonPath("$.price").value(520.0));
    }

    @Test
    void kitchenCanMarkADishSoldOutButCannotEditIt() throws Exception {
        String body = objectMapper.writeValueAsString(new AvailabilityUpdateRequest(false));
        mockMvc.perform(patch("/api/menu/1/availability").header("Authorization", token("ROLE_KITCHEN"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availabilityStatus").value(false));

        mockMvc.perform(put("/api/menu/1").header("Authorization", token("ROLE_KITCHEN"))
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t4")))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminCanDeleteADish() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/menu").header("Authorization", token("ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t5")))
                .andExpect(status().isCreated()).andReturn();
        long id = objectMapper.readTree(created.getResponse().getContentAsString()).get("itemId").asLong();

        mockMvc.perform(delete("/api/menu/" + id).header("Authorization", token("ROLE_STAFF")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/menu/" + id).header("Authorization", token("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        String forged = token("ROLE_ADMIN", "an-attacker-chosen-secret-that-is-at-least-64-bytes-long-xxxxxxxxxxxx", 600_000);
        mockMvc.perform(post("/api/menu").header("Authorization", forged)
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t6")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        mockMvc.perform(post("/api/menu").header("Authorization", token("ROLE_ADMIN", SECRET, -1_000))
                        .contentType(MediaType.APPLICATION_JSON).content(dish("t7")))
                .andExpect(status().isUnauthorized());
    }
}
