package ma.ensak.smartcampus.model;

/** État d'une réservation. */
public enum BookingStatus {
    /** Amphithéâtre : en attente de validation par l'administration (SC-43). */
    PENDING,
    /** Réservation acceptée : la salle est bloquée sur ce créneau. */
    CONFIRMED,
    /** Annulée par son auteur (SC-17) : le créneau est de nouveau libre. */
    CANCELLED,
    /** SC-62 : présence non confirmée 15 min après le début : la salle est libérée pour les autres. */
    RELEASED,
    /** Refusée par l'administration ; le créneau redevient libre. */
    REFUSED
}
