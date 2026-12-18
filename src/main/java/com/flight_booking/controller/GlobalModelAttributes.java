package com.flight_booking.controller;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.UserRole;
import com.flight_booking.repository.UserRepository;
import com.flight_booking.service.NotificationService;
import java.security.Principal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAttributes {

    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public GlobalModelAttributes(UserRepository userRepository, NotificationService notificationService) {
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @ModelAttribute
    public void addCurrentUser(Model model, Principal principal) {
        if (principal == null) {
            return;
        }
        userRepository.findByUsername(principal.getName()).ifPresent(user -> {
            model.addAttribute("currentUser", user);
            model.addAttribute("currentUserInitials", initials(user));
            if (user.role() == UserRole.PASSENGER) {
                model.addAttribute("unreadNotificationCount", notificationService.countUnread(user.id()));
            }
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
