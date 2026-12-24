package ma.ensak.smartcampus.model;

/** SC-64 : type d'une notification affichée dans l'application. */
public enum NotificationType {
    /** SC-45 */
    BOOKING_CONFIRMED,
    /** SC-46 */
    BOOKING_REMINDER,
    /** SC-47 */
    BOOKING_CANCELLED_BY_ADMIN,
    /** SC-47 */
    BOOKING_REFUSED_BY_ADMIN
}