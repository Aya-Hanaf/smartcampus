package ma.ensak.smartcampus.dto;

import java.util.List;

/** SC-64 : corps de PATCH /api/notifications/me. Sans "ids" (ou sans corps), tout est marqué comme lu. */
public record MarkNotificationsReadRequest(List<Long> ids) {
}