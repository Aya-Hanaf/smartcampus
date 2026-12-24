package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** SC-64 : notification affichée dans l'application (icône cloche), en plus de l'e-mail. */
@Entity
@Table(name = "notifications", indexes = @Index(name = "idx_notification_user", columnList = "user_id, is_read"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // CASCADE : supprimer un utilisateur supprime aussi ses notifications (ON DELETE CASCADE en base)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationType type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    /** Réservation concernée (pour ouvrir le détail depuis la cloche). */
    @Column(name = "booking_id")
    private Long bookingId;

    // "read" peut poser problème selon la base : la colonne s'appelle is_read
    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Notification() {
        // requis par JPA
    }

    public Notification(User user, NotificationType type, String title, String message, Long bookingId) {
        this.user = user;
        this.type = type;
        this.title = title;
        this.message = message;
        this.bookingId = bookingId;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public NotificationType getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public Long getBookingId() { return bookingId; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}