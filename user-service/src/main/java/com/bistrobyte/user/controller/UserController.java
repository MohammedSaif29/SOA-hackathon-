package com.bistrobyte.user.controller;

import com.bistrobyte.user.dto.*;
import com.bistrobyte.user.security.AuthUser;
import com.bistrobyte.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * User accounts: full CRUD.
 * <ul>
 *   <li>/me endpoints: any signed-in user, acting on themselves (identity comes from the JWT).</li>
 *   <li>List and lookup: admin and floor staff. Lookup by id is also allowed for yourself.</li>
 *   <li>Create, update, delete: admin only.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // ── Self-service ──────────────────────────────────────────────

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(userService.getUserByUsername(me.username()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateMyProfile(@AuthenticationPrincipal AuthUser me,
                                                        @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(userService.updateProfile(me.username(), request));
    }

    @PutMapping("/me/password")
    public ResponseEntity<Map<String, String>> changeMyPassword(@AuthenticationPrincipal AuthUser me,
                                                                @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(me.username(), request);
        return ResponseEntity.ok(Map.of("message", "Password changed"));
    }

    // ── Read ──────────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        // Ownership check: customers may only look themselves up (previously anyone signed in could read any user).
        boolean allowed = me.isAdmin() || "ROLE_STAFF".equals(me.role()) || id.equals(me.userId());
        if (!allowed) {
            throw new AccessDeniedException("You can only view your own account.");
        }
        return ResponseEntity.ok(userService.getUserById(id));
    }

    // ── Create / Update / Delete (admin) ──────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return new ResponseEntity<>(userService.createUser(request), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id,
                                                   @Valid @RequestBody UpdateUserRequest request,
                                                   @AuthenticationPrincipal AuthUser me) {
        return ResponseEntity.ok(userService.updateUser(id, request, me.userId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteUser(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        userService.deleteUser(id, me.userId());
        return ResponseEntity.ok(Map.of("message", "User deleted"));
    }
}
