package ma.ensak.smartcampus.dto;

import ma.ensak.smartcampus.model.Notification;
import ma.ensak.smartcampus.model.NotificationType;

import java.time.LocalDateTime;

/** SC-64 : une notification, telle qu'affichée dans la liste de la cloche. */
public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        Long bookingId,
        boolean read,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getMessage(), notification.getBookingId(), notification.isRead(),
                notification.getCreatedAt());
    }
}