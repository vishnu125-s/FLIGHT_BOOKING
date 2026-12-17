package com.flight_booking.config;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.UserRole;
import com.flight_booking.repository.UserRepository;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

public class PortalAuthenticationProvider implements AuthenticationProvider {

    public static final class PortalMismatchException extends AuthenticationException {
        public PortalMismatchException(String msg) {
            super(msg);
        }
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRole expectedRole;

    public PortalAuthenticationProvider(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        UserRole expectedRole
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.expectedRole = expectedRole;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getName();
        Object creds = authentication.getCredentials();
        String rawPassword = creds != null ? creds.toString() : "";

        AppUser user = userRepository.findByUsername(username)
            .orElseThrow(() -> new BadCredentialsException("Invalid username or password."));

        if (!passwordEncoder.matches(rawPassword, user.passwordHash())) {
            throw new BadCredentialsException("Invalid username or password.");
        }

        if (user.role() != expectedRole) {
            String msg = expectedRole == UserRole.ADMIN
                ? "This portal is for admins only."
                : "This portal is for passengers only.";
            throw new PortalMismatchException(msg);
        }

        return new UsernamePasswordAuthenticationToken(
            user.username(),
            null,
            List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()))
        );
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
