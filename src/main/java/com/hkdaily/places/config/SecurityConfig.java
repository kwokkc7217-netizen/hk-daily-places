package com.hkdaily.places.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;

/**
 * Phase 2: CMS login protection.
 * <p>
 * Public pages (home, detail, category) and the React CMS shell (/admin/**)
 * need no login; the real data API (/api/admin/**) needs ADMIN.
 * Login / logout / 401 all return JSON (no redirect), so React fetch can use them.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(PathRequest.toStaticResources().atCommonLocations()).permitAll()
                .requestMatchers("/", "/place/**", "/category/**", "/search", "/api/hello", "/ads.txt", "/robots.txt", "/sitemap.xml", "/error").permitAll()
                // Phase 3: daily cron internal API (the controller checks DAILY_JOB_TOKEN)
                .requestMatchers("/api/internal/**").permitAll()
                .requestMatchers("/admin/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().denyAll()
            )
            .formLogin(form -> form
                .loginProcessingUrl("/api/admin/login")
                .successHandler((req, res, authentication) -> {
                    res.setStatus(HttpServletResponse.SC_OK);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"ok\":true}");
                })
                .failureHandler((req, res, exception) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"ok\":false}");
                })
            )
            .logout(logout -> logout
                .logoutUrl("/api/admin/logout")
                .logoutSuccessHandler((req, res, authentication) -> {
                    res.setStatus(HttpServletResponse.SC_OK);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"ok\":true}");
                })
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, exception) ->
                    res.sendError(HttpServletResponse.SC_UNAUTHORIZED))
            )
            .csrf(csrf -> {
                CsrfTokenRequestHandler spaHandler = (request, response, csrfToken) ->
                        csrfToken.get(); // Resolve now, so CookieCsrfTokenRepository writes the Set-Cookie
                csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        // Every response issues an XSRF-TOKEN cookie right away
                        // (without this, a plain API 401 response sets no cookie
                        // and React cannot get a token to log in)
                        .csrfTokenRequestHandler(spaHandler)
                        // /api/internal is machine-to-machine (X-Job-Token auth, no browser cookie),
                        // so it is exempt from CSRF — otherwise the cron has no CSRF token
                        // and gets 403 before reaching the controller
                        .ignoringRequestMatchers("/api/internal/**");
            });
        return http.build();
    }
}
