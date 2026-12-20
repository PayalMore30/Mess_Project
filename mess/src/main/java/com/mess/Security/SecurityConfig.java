
package com.mess.Security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    // Password encryption
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Security configuration
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            // Keep your existing CSRF setting
            .csrf(csrf -> {})

            .authorizeHttpRequests(auth -> auth

                // Public pages and static resources
                .requestMatchers(
                    "/",
                    "/register",
                    "/login",
                    "/api/auth/status",
                    "/plans",
                    
                    "/checkout",
                    "/css/**",
                    "/js/**",
                    "/CSS/**",
                    "/JS/**",
                    "/images/**"
                ).permitAll()

                // Admin pages
                .requestMatchers("/admin/**").hasRole("ADMIN")

                // Only admins can modify food through these API endpoints
                .requestMatchers(HttpMethod.POST, "/api/foods/**")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/foods/**")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/foods/**")
                    .hasRole("ADMIN")

                // Customer pages require login
                .requestMatchers(
                    "/dashboard",
                    "/cart",
                    "/orders",
                    "/profile",
                    "/subscribe"
                ).authenticated()

                // Preserve the existing rule for other URLs
                .anyRequest().permitAll()
            )

            // Login configuration
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")

                // Redirect according to the authenticated user's role
                .successHandler((request, response, authentication) -> {

                    boolean admin = authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                            "ROLE_ADMIN".equals(authority.getAuthority())
                        );

                    String contextPath = request.getContextPath();

                    if (admin) {
                        response.sendRedirect(contextPath + "/admin");
                    } else {
                        response.sendRedirect(contextPath + "/");
                    }
                })

                .failureUrl("/login?error=true")
                .permitAll()
            )

            // Logout configuration
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/")
                .permitAll()
            );

        return http.build();
    }
}
