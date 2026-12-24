package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.dto.NotificationPreferences;
import ma.ensak.smartcampus.dto.UpdateProfileRequest;
import ma.ensak.smartcampus.service.UserProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * SC-54 : profil de l'utilisateur connecté. SC-46 : ses préférences de notification.
 * Aucune route ne prend d'identifiant : l'utilisateur est toujours celui du jeton,
 * il est donc impossible de modifier le profil de quelqu'un d'autre.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserProfileService userProfileService;

    public UserController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    public CurrentUserResponse getMyProfile(@AuthenticationPrincipal UserDetails principal) {
        return userProfileService.getProfile(principal.getUsername());
    }

    @PutMapping("/me")
    public CurrentUserResponse updateMyProfile(@AuthenticationPrincipal UserDetails principal,
                                               @Valid @RequestBody UpdateProfileRequest request) {
        return userProfileService.updateFullName(principal.getUsername(), request.fullName());
    }

    /** SC-46 */
    @GetMapping("/me/preferences")
    public NotificationPreferences getMyPreferences(@AuthenticationPrincipal UserDetails principal) {
        return userProfileService.getPreferences(principal.getUsername());
    }

    /** SC-46 : {"bookingReminders": false} désactive les rappels avant les réservations. */
    @PutMapping("/me/preferences")
    public NotificationPreferences updateMyPreferences(@AuthenticationPrincipal UserDetails principal,
                                                       @Valid @RequestBody NotificationPreferences request) {
        return userProfileService.updatePreferences(principal.getUsername(), request.bookingReminders());
    }
}