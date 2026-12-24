package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.dto.MarkNotificationsReadRequest;
import ma.ensak.smartcampus.dto.NotificationListResponse;
import ma.ensak.smartcampus.service.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** SC-64 : notifications de l'utilisateur connecté (jeton JWT obligatoire). */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** Liste + nombre de non lues (badge de la cloche). */
    @GetMapping("/me")
    public NotificationListResponse myNotifications(@AuthenticationPrincipal UserDetails principal) {
        return notificationService.myNotifications(principal.getUsername());
    }

    /** {"ids": [3, 5]} marque ces notifications comme lues ; sans corps, tout est marqué comme lu. */
    @PatchMapping("/me")
    public NotificationListResponse markAsRead(@AuthenticationPrincipal UserDetails principal,
                                               @RequestBody(required = false) MarkNotificationsReadRequest request) {
        return notificationService.markAsRead(principal.getUsername(), request == null ? null : request.ids());
    }
}