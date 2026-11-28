package com.bistrobyte.user.config;

import com.bistrobyte.user.entity.Role;
import com.bistrobyte.user.entity.User;
import com.bistrobyte.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            logger.info("Seeding initial BistroByte user accounts...");

            // 1. Admin
            User admin = new User(
                    "admin",
                    "admin@bistrobyte.com",
                    passwordEncoder.encode("admin123"),
                    "Kavita Rao (General Manager)",
                    "+91-98100-00101",
                    Role.ROLE_ADMIN
            );
            userRepository.save(admin);

            // 2. Kitchen Staff / Chef
            User kitchen = new User(
                    "kitchen",
                    "kitchen@bistrobyte.com",
                    passwordEncoder.encode("kitchen123"),
                    "Head Chef Arjun Mehra",
                    "+91-98100-00102",
                    Role.ROLE_KITCHEN
            );
            userRepository.save(kitchen);

            // 3. Service Staff / Waiter
            User staff = new User(
                    "staff",
                    "staff@bistrobyte.com",
                    passwordEncoder.encode("staff123"),
                    "Floor Lead Priya Sharma",
                    "+91-98100-00103",
                    Role.ROLE_STAFF
            );
            userRepository.save(staff);

            // 4. Sample Customer
            User customer = new User(
                    "customer",
                    "customer@bistrobyte.com",
                    passwordEncoder.encode("customer123"),
                    "Ananya Iyer",
                    "+91-98100-00104",
                    Role.ROLE_CUSTOMER
            );
            userRepository.save(customer);

            logger.info("Initialized 4 BistroByte users: admin, kitchen, staff, customer (passwords: <role>123)");
        } else {
            // One-time upgrade of the earlier seed profiles to Indian names / +91 numbers.
            // Only touches the four demo accounts, and only if they still have the old names.
            upgradeLegacyProfile("admin", "Restaurant General Manager", "Kavita Rao (General Manager)", "+91-98100-00101");
            upgradeLegacyProfile("kitchen", "Head Chef Marco", "Head Chef Arjun Mehra", "+91-98100-00102");
            upgradeLegacyProfile("staff", "Floor Lead Elena", "Floor Lead Priya Sharma", "+91-98100-00103");
            upgradeLegacyProfile("customer", "Sophie Andersson", "Ananya Iyer", "+91-98100-00104");
        }
    }

    private void upgradeLegacyProfile(String username, String oldFullName, String newFullName, String newPhone) {
        userRepository.findByUsername(username).ifPresent(user -> {
            if (oldFullName.equals(user.getFullName())) {
                user.setFullName(newFullName);
                user.setPhoneNumber(newPhone);
                userRepository.save(user);
            }
        });
    }
}
