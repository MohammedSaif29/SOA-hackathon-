package com.bistrobyte.user;

import com.bistrobyte.user.dto.AuthRequest;
import com.bistrobyte.user.repository.UserRepository;
import com.bistrobyte.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Registration, roles and user CRUD over HTTP, using real tokens from /login. */
@SpringBootTest
@AutoConfigureMockMvc
class UserSecurityTest {

    @Autowired private MockMvc mvc;
    @Autowired private UserService userService;
    @Autowired private UserRepository users;
    @Autowired private ObjectMapper json;

    private String bearer(String username, String password) {
        return "Bearer " + userService.login(new AuthRequest(username, password)).getToken();
    }

    private long idOf(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }

    @Test
    void signUpCannotChooseARole() throws Exception {
        // The old bug: sending "role":"ROLE_ADMIN" in a public sign-up created an admin.
        String body = """
                {"username":"sneaky","email":"sneaky@test.com","password":"secret12","role":"ROLE_ADMIN"}""";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_CUSTOMER"));
    }

    @Test
    void listingUsersNeedsAdminOrStaff() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").header("Authorization", bearer("customer", "customer123"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").header("Authorization", bearer("staff", "staff123"))).andExpect(status().isOk());
    }

    @Test
    void customerCanReadOnlyTheirOwnAccount() throws Exception {
        String customer = bearer("customer", "customer123");
        mvc.perform(get("/api/users/" + idOf("customer")).header("Authorization", customer)).andExpect(status().isOk());
        mvc.perform(get("/api/users/" + idOf("admin")).header("Authorization", customer)).andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateUpdateAndDeleteAccounts() throws Exception {
        String admin = bearer("admin", "admin123");

        MvcResult created = mvc.perform(post("/api/users").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"chef_ravi","email":"ravi@test.com","password":"tandoor1","fullName":"Ravi","role":"ROLE_KITCHEN"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_KITCHEN"))
                .andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(put("/api/users/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Ravi Kumar","email":"ravi@test.com","role":"ROLE_STAFF"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_STAFF"))
                .andExpect(jsonPath("$.fullName").value("Ravi Kumar"));

        // Staff cannot delete; admin can; admin cannot delete themselves.
        mvc.perform(delete("/api/users/" + id).header("Authorization", bearer("staff", "staff123"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/users/" + id).header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(delete("/api/users/" + idOf("admin")).header("Authorization", admin)).andExpect(status().isConflict());
    }

    @Test
    void usersCanEditTheirOwnProfileAndPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"meera","email":"meera@test.com","password":"first123"}"""))
                .andExpect(status().isCreated());
        String me = bearer("meera", "first123");

        mvc.perform(put("/api/users/me").header("Authorization", me).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Meera Pillai","email":"meera@test.com","phoneNumber":"+91 90000 12345"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Meera Pillai"));

        mvc.perform(put("/api/users/me/password").header("Authorization", me).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"wrong-one","newPassword":"second123"}"""))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/me/password").header("Authorization", me).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"first123","newPassword":"second123"}"""))
                .andExpect(status().isOk());
        bearer("meera", "second123"); // new password works
    }

    @Test
    void wrongPasswordsLockTheLoginWith429() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username":"brute","email":"brute@test.com","password":"correct1"}"""));
        String wrong = """
                {"username":"brute","password":"nope"}""";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}
