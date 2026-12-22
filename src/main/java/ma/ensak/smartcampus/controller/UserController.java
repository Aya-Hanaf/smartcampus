package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.CurrentUserResponse;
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
 * SC-54 : profil de l'utilisateur connecté (jeton JWT obligatoire).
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
}