package ma.ensak.smartcampus.dto;

import java.util.List;

/** SC-64 : réponse de GET /api/notifications/me (le nombre de non lues sert au badge de la cloche). */
public record NotificationListResponse(long unreadCount, List<NotificationResponse> notifications) {
}