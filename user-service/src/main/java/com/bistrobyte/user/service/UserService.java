package com.bistrobyte.user.service;

import com.bistrobyte.user.dto.*;
import com.bistrobyte.user.entity.Role;
import com.bistrobyte.user.entity.User;
import com.bistrobyte.user.repository.UserRepository;
import com.bistrobyte.user.security.JwtUtil;
import com.bistrobyte.user.security.LoginAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final LoginAttemptService loginAttempts;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtil jwtUtil,
                       LoginAttemptService loginAttempts) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.loginAttempts = loginAttempts;
    }

    // ───────────────────────────── Authentication ─────────────────────────────

    /** Public sign-up. Always creates a CUSTOMER: roles can only be granted by an admin. */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        ensureUsernameFree(request.getUsername());
        ensureEmailFree(request.getEmail(), null);

        User user = new User(
                request.getUsername().trim(),
                request.getEmail().trim(),
                passwordEncoder.encode(request.getPassword()),
                blankToNull(request.getFullName()),
                blankToNull(request.getPhoneNumber()),
                Role.ROLE_CUSTOMER
        );

        User savedUser = userRepository.save(user);
        log.info("New customer registered: {} (id {})", savedUser.getUsername(), savedUser.getId());
        return toAuthResponse(savedUser);
    }

    public AuthResponse login(AuthRequest request) {
        String login = request.getUsername();
        loginAttempts.checkNotLocked(login);

        User user = userRepository.findByUsernameOrEmail(login, login).orElse(null);
        // Same message whether the username or the password is wrong, so attackers can't probe for usernames.
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginAttempts.onFailure(login);
            throw new IllegalArgumentException("Invalid username or password");
        }

        loginAttempts.onSuccess(login);
        return toAuthResponse(user);
    }

    public TokenValidationResponse validateToken(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        return jwtUtil.parse(token)
                .map(u -> new TokenValidationResponse(true, u.userId(), u.username(), u.role(), "Token is valid"))
                .orElseGet(() -> new TokenValidationResponse(false, null, null, null, "Invalid or expired token"));
    }

    // ───────────────────────────── Read ─────────────────────────────

    public UserResponse getUserById(Long id) {
        return mapToUserResponse(findUser(id));
    }

    public UserResponse getUserByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found with username: " + username));
        return mapToUserResponse(user);
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::mapToUserResponse)
                .collect(Collectors.toList());
    }

    // ───────────────────────────── Create / Update / Delete (admin) ─────────────────────────────

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        ensureUsernameFree(request.username());
        ensureEmailFree(request.email(), null);

        User user = new User(
                request.username().trim(),
                request.email().trim(),
                passwordEncoder.encode(request.password()),
                blankToNull(request.fullName()),
                blankToNull(request.phoneNumber()),
                request.role()
        );
        User saved = userRepository.save(user);
        log.info("Admin created account {} with role {}", saved.getUsername(), saved.getRole());
        return mapToUserResponse(saved);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request, Long actingUserId) {
        User user = findUser(id);
        ensureEmailFree(request.email(), id);

        boolean losesAdmin = user.getRole() == Role.ROLE_ADMIN && request.role() != Role.ROLE_ADMIN;
        if (losesAdmin && id.equals(actingUserId)) {
            throw new IllegalStateException("You can't remove your own admin role.");
        }
        if (losesAdmin && userRepository.countByRole(Role.ROLE_ADMIN) <= 1) {
            throw new IllegalStateException("This is the last admin account, so its role can't be changed.");
        }

        user.setFullName(blankToNull(request.fullName()));
        user.setEmail(request.email().trim());
        user.setPhoneNumber(blankToNull(request.phoneNumber()));
        user.setRole(request.role());
        log.info("Admin updated account {} (role {})", user.getUsername(), user.getRole());
        return mapToUserResponse(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long id, Long actingUserId) {
        User user = findUser(id);
        if (id.equals(actingUserId)) {
            throw new IllegalStateException("You can't delete your own account while signed in.");
        }
        if (user.getRole() == Role.ROLE_ADMIN && userRepository.countByRole(Role.ROLE_ADMIN) <= 1) {
            throw new IllegalStateException("This is the last admin account and can't be deleted.");
        }
        userRepository.delete(user);
        log.info("Admin deleted account {} (id {})", user.getUsername(), id);
    }

    // ───────────────────────────── Self-service (any signed-in user) ─────────────────────────────

    @Transactional
    public UserResponse updateProfile(String username, UpdateProfileRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found with username: " + username));
        ensureEmailFree(request.email(), user.getId());
        user.setFullName(blankToNull(request.fullName()));
        user.setEmail(request.email().trim());
        user.setPhoneNumber(blankToNull(request.phoneNumber()));
        return mapToUserResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found with username: " + username));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (request.currentPassword().equals(request.newPassword())) {
            throw new IllegalArgumentException("New password must be different from the current one");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        log.info("Password changed for {}", username);
    }

    // ───────────────────────────── Helpers ─────────────────────────────

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found with id: " + id));
    }

    private void ensureUsernameFree(String username) {
        if (username != null && userRepository.existsByUsername(username.trim())) {
            throw new IllegalArgumentException("Username is already taken: " + username);
        }
    }

    /** @param ownId the user being edited (their current email is fine), or null when creating */
    private void ensureEmailFree(String email, Long ownId) {
        if (email == null) return;
        userRepository.findByEmail(email.trim()).ifPresent(existing -> {
            if (ownId == null || !existing.getId().equals(ownId)) {
                throw new IllegalArgumentException("Email is already registered: " + email);
            }
        });
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private AuthResponse toAuthResponse(User user) {
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole().name());
        return new AuthResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                jwtUtil.getExpirationMs()
        );
    }

    private UserResponse mapToUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getPhoneNumber(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
