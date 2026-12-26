package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "room_issues", indexes = @Index(name = "idx_room_issues_room_status",
        columnList = "room_id, status"))
public class RoomIssue {
    public enum Status { OPEN, IN_PROGRESS, RESOLVED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    protected RoomIssue() {}

    public RoomIssue(Room room, User author, String description, LocalDateTime createdAt) {
        this.room = room;
        this.author = author;
        this.description = description;
        this.createdAt = createdAt;
        this.status = Status.OPEN;
    }

    public Long getId() { return id; }
    public Room getRoom() { return room; }
    public User getAuthor() { return author; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
