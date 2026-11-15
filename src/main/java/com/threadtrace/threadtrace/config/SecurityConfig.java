package com.threadtrace.threadtrace.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                // Public Web UI, Digital Product Passport & Health endpoints (FR7, FR8, C4)
                .requestMatchers("/", "/index.html", "/favicon.ico", "/passport/**", "/api/v1/public/**", "/actuator/health/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/lots/*/verify").permitAll()
                // Authenticated endpoints
                .anyRequest().authenticated()
            )
            .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder encoder) {
        UserDetails operator = User.builder()
                .username("factory_op")
                .password(encoder.encode("op123"))
                .roles("OPERATOR")
                .build();

        UserDetails brandA = User.builder()
                .username("brand_zara")
                .password(encoder.encode("zara123"))
                .roles("BRAND")
                .build();

        UserDetails brandB = User.builder()
                .username("brand_hm")
                .password(encoder.encode("hm123"))
                .roles("BRAND")
                .build();

        UserDetails auditor = User.builder()
                .username("auditor")
                .password(encoder.encode("audit123"))
                .roles("AUDITOR", "OPERATOR")
                .build();

        return new InMemoryUserDetailsManager(operator, brandA, brandB, auditor);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}