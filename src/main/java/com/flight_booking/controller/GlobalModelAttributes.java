package com.flight_booking.controller;

import com.flight_booking.model.AppUser;
import com.flight_booking.repository.UserRepository;
import java.security.Principal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAttributes {

    private final UserRepository userRepository;

    public GlobalModelAttributes(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @ModelAttribute
    public void addCurrentUser(Model model, Principal principal) {
        if (principal == null) {
            return;
        }
        userRepository.findByUsername(principal.getName()).ifPresent(user -> {
            model.addAttribute("currentUser", user);
            model.addAttribute("currentUserInitials", initials(user));
        });
    }

    private String initials(AppUser user) {
        String name = user.fullName() != null ? user.fullName().trim() : user.username();
        String[] parts = name.split("\\s+");
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase();
        }
        return name.substring(0, Math.min(2, name.length())).toUpperCase();
    }
}
