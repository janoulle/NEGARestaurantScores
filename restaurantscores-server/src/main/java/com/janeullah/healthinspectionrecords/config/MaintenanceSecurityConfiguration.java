package com.janeullah.healthinspectionrecords.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class MaintenanceSecurityConfiguration {
    @Bean
    SecurityFilterChain maintenanceSecurity(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(access -> access
                .requestMatchers("/admin/**", "/actuator/**", "/healthcheck/testFirebaseConnectivity")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/**").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/**").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Includes Spring Data REST writes, not only the custom controllers.
                .anyRequest().hasRole("ADMIN"))
            .cors(Customizer.withDefaults())
            .csrf(Customizer.withDefaults())
            .httpBasic(Customizer.withDefaults())
            .formLogin(form -> form.disable())
            .logout(logout -> logout.disable());
        return http.build();
    }

    @Bean
    PasswordEncoder maintenancePasswordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService maintenanceUsers(
            @Value("${maintenance.admin.username:}") String username,
            @Value("${maintenance.admin.password-hash:}") String passwordHash) {
        if (username.isBlank() && passwordHash.isBlank()) {
            // An explicit empty service also prevents Boot's generated-password user.
            return new InMemoryUserDetailsManager();
        }
        if (username.isBlank() || !passwordHash.startsWith("{bcrypt}") || passwordHash.length() != 68) {
            throw new IllegalArgumentException("Maintenance access requires a username and a bcrypt password hash");
        }
        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(passwordHash).roles("ADMIN").build());
    }
}
