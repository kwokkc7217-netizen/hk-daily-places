package com.hkdaily.places.seed;

import com.hkdaily.places.model.AdminUser;
import com.hkdaily.places.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * One-off bootstrap: when admin_users is empty, creates the first admin from the
 * ADMIN_USERNAME / ADMIN_PASSWORD env vars (password BCrypt-hashed right away).
 * <p>
 * After that, manage accounts on the CMS "Admins" page and the two env vars can go.
 * No admin and no env vars means just a WARN, no crash — CMS login stays
 * unavailable until someone sets the env vars and redeploys.
 */
@Component
@Order(1)
public class AdminUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapUsername;
    private final String bootstrapPassword;

    public AdminUserSeeder(AdminUserRepository adminUserRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${ADMIN_USERNAME:}") String bootstrapUsername,
                           @Value("${ADMIN_PASSWORD:}") String bootstrapPassword) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapUsername = bootstrapUsername;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    public void run(String... args) {
        if (adminUserRepository.count() > 0) {
            return;
        }
        if (bootstrapUsername == null || bootstrapUsername.isBlank()
                || bootstrapPassword == null || bootstrapPassword.isBlank()) {
            log.warn("No admin users exist and ADMIN_USERNAME/ADMIN_PASSWORD not set — "
                    + "CMS login unavailable until bootstrap env vars are set");
            return;
        }
        AdminUser admin = new AdminUser();
        admin.setUsername(bootstrapUsername.strip());
        admin.setPasswordHash(passwordEncoder.encode(bootstrapPassword));
        admin.setRole("ADMIN");
        adminUserRepository.save(admin);
        log.info("Bootstrapped initial admin user '{}'", bootstrapUsername.strip());
    }
}
