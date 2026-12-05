package com.hkdaily.places.config;

import com.hkdaily.places.repository.AdminUserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * CMS admin accounts: DB-backed (admin_users table), passwords stored as BCrypt hashes.
 * <p>
 * The first admin is created once by AdminUserSeeder from the ADMIN_USERNAME /
 * ADMIN_PASSWORD env vars; after that, add / delete / change passwords on the
 * CMS "Admins" page and the env vars can be removed.
 */
@Configuration
public class AdminUserConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(AdminUserRepository adminUserRepository) {
        return username -> adminUserRepository.findByUsername(username)
                .map(u -> User.withUsername(u.getUsername())
                        .password(u.getPasswordHash())
                        .roles(u.getRole())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Admin not found: " + username));
    }
}
