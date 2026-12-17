package com.flight_booking.config;

import com.flight_booking.model.UserRole;
import com.flight_booking.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain adminSecurityFilterChain(
        HttpSecurity http,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder
    ) throws Exception {
        http
            .securityMatcher("/admin/**")
            .authenticationManager(new ProviderManager(
                new PortalAuthenticationProvider(userRepository, passwordEncoder, UserRole.ADMIN)
            ))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/admin/login").permitAll()
                .anyRequest().hasRole("ADMIN")
            )
            .formLogin(form -> form
                .loginPage("/admin/login")
                .loginProcessingUrl("/admin/login")
                .defaultSuccessUrl("/admin/dashboard", true)
                .failureHandler(portalFailureHandler("/admin/login"))
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/admin/logout")
                .logoutSuccessUrl("/")
                .permitAll()
            )
            .exceptionHandling(ex -> ex.accessDeniedPage("/access-denied"));
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain passengerSecurityFilterChain(
        HttpSecurity http,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder
    ) throws Exception {
        http
            .authenticationManager(new ProviderManager(
                new PortalAuthenticationProvider(userRepository, passwordEncoder, UserRole.PASSENGER)
            ))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/", "/track", "/track/**",
                    "/passenger/login", "/passenger/register",
                    "/css/**", "/js/**", "/img/**", "/images/**", "/error", "/access-denied"
                ).permitAll()
                .requestMatchers("/passenger/**").hasRole("PASSENGER")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/passenger/login")
                .loginProcessingUrl("/passenger/login")
                .defaultSuccessUrl("/passenger/home", true)
                .failureHandler(portalFailureHandler("/passenger/login"))
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/")
                .permitAll()
            )
            .exceptionHandling(ex -> ex.accessDeniedPage("/access-denied"));
        return http.build();
    }

    private AuthenticationFailureHandler portalFailureHandler(String loginUrl) {
        return (request, response, exception) -> {
            if (exception instanceof PortalAuthenticationProvider.PortalMismatchException) {
                response.sendRedirect(loginUrl + "?portalError=true");
            } else {
                response.sendRedirect(loginUrl + "?error=true");
            }
        };
    }
}
