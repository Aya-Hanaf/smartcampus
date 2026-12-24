package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Réservation d'une salle par un utilisateur sur un créneau (SC-16). */
@Entity
@Table(name = "bookings", indexes = @Index(name = "idx_booking_room_time", columnList = "room_id, start_time, end_time"))
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // "start" et "end" sont des mots réservés en SQL : on nomme les colonnes start_time / end_time
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** SC-46 : date d'envoi du rappel ; null tant qu'il n'est pas parti (un seul rappel par réservation). */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    protected Booking() {
        // requis par JPA
    }

    public Booking(User user, Room room, LocalDateTime startTime, LocalDateTime endTime, BookingStatus status) {
        this.user = user;
        this.room = room;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Room getRoom() { return room; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public BookingStatus getStatus() { return status; }
    public void setStatus(BookingStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getReminderSentAt() { return reminderSentAt; }
    public void setReminderSentAt(LocalDateTime reminderSentAt) { this.reminderSentAt = reminderSentAt; }
}